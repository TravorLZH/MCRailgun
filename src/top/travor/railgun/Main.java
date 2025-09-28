package top.travor.railgun;

import java.util.List;
import java.util.ArrayList;

import org.bukkit.*;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Fireball;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.metadata.FixedMetadataValue;
import org.bukkit.metadata.MetadataValue;
import org.bukkit.metadata.Metadatable;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public class Main extends JavaPlugin implements Listener {
	@Override
	public void onEnable(){
		getLogger().info("Enabled!");
		getServer().getPluginManager().registerEvents(this,this);
	}
	@Override
	public void onDisable(){
		getLogger().info("Disabled!");
	}
	private void setMetadata(Metadatable obj, String key, Object value) {
		obj.setMetadata(key,new FixedMetadataValue(this,value));
	}
	private Object getMetadata(Metadatable obj,String key) {
		for(MetadataValue val:obj.getMetadata(key)){
			if(val.getOwningPlugin()==this)
				return val.value();
		}
		return null;
	}
	private void launchRailgun(Player pl){
		double w=2.0;
		Fireball fb=pl.launchProjectile(Fireball.class);
		List<Location> locs=new ArrayList<Location>();
		locs.add(fb.getLocation());
		setMetadata(fb,"locs",locs);
		Location loc0=pl.getEyeLocation();
		BukkitTask tsk=getServer().getScheduler().runTaskTimer(this,()->{
			Location fbloc=fb.getLocation();
			if(!fb.isValid() || fbloc.distance(loc0)>400){
				int id=(int)getMetadata(fb,"railgun");
				getServer().getScheduler().cancelTask(id);
				fb.getWorld().createExplosion(fb.getLocation(),10,true);
				fb.remove();
			}
			pl.getWorld().spawnParticle(Particle.FLASH,fbloc,1);
			pl.getWorld().createExplosion(fbloc,0.5f);
			pl.getWorld().spawnParticle(Particle.FLAME, fbloc, 1);
			List<Location> ls=(List<Location>)getMetadata(fb,"locs");
			ls.add(fbloc);
			setMetadata(fb,"locs",ls);
			// Draw trajectory
			for(Location loc:ls) {
				double t0=fbloc.distance(loc0);
				for(double t=t0-1;t<t0+1;t+=0.1) {
					Vector vec = new Vector(-Math.cos(w*t), -Math.sin(w*t), t-t0); // Clockwise
					vec.rotateAroundX(Math.toRadians(loc0.getPitch()));
					vec.rotateAroundY(-Math.toRadians(loc0.getYaw()));
					pl.getWorld().spawnParticle(Particle.VILLAGER_HAPPY,fbloc.clone().add(vec),1);
				}
			}
		},5,1);
		setMetadata(fb,"railgun",tsk.getTaskId());
	}
	@EventHandler
	public void onPlayerInteract(PlayerInteractEvent ev){
		Player pl=ev.getPlayer();
		if(!pl.isOp())
			return;
		ItemStack itm=ev.getItem();
		if(ev.getMaterial()==Material.ENDER_EYE && itm.getItemMeta().getDisplayName().equals("Railgun")) {
			ev.setCancelled(true);
			if (itm.equals(pl.getInventory().getItemInOffHand())) {
				pl.sendMessage(ChatColor.RED + "Railgun can only be used in main hand" + ChatColor.RESET);
				return;
			}
			if (pl.getGameMode() != GameMode.CREATIVE)
				if (itm.getAmount() > 1)
					itm.setAmount(itm.getAmount() - 1);
				else
					pl.getInventory().remove(itm);
			launchRailgun(pl);
		}/*else if(ev.getMaterial()==Material.BLAZE_ROD){
			// TODO: Test magnetic field
			//Location loc0=new Location(pl.getWorld(),pl.getEyeLocation().getX(),pl.getEyeLocation().getY(),pl.getEyeLocation().getZ());
			Location loc0=pl.getEyeLocation();
			Fireball fb=pl.getWorld().spawn(loc0,Fireball.class);
			double w=2.0;
			fb.setVelocity(loc0.getDirection().normalize());

			BukkitTask tsk=getServer().getScheduler().runTaskTimer(this,()->{
				Location fbloc=fb.getLocation();
				if(!fb.isValid() || fbloc.distance(loc0)>50){
					int id=(int)getMetadata(fb,"rg");
					getServer().getScheduler().cancelTask(id);
					fb.remove();
				}
				double t0=fbloc.distance(loc0);
				for(double t=t0-1;t<t0+1;t+=0.1) {
					Vector vec = new Vector(-Math.cos(w*t), -Math.sin(w*t), t-t0); // Clockwise
					vec.rotateAroundX(Math.toRadians(loc0.getPitch()));
					vec.rotateAroundY(-Math.toRadians(loc0.getYaw()));
					pl.getWorld().spawnParticle(Particle.VILLAGER_HAPPY,fbloc.clone().add(vec),1);
				}
			},5,1);
			setMetadata(fb,"rg",tsk.getTaskId());
		}*/
	}
	@EventHandler
	public void onEntityRemoved(EntityDeathEvent ev){
		Entity dead=ev.getEntity();
		if(getMetadata(dead,"railgun")==null)
			return;
		int id=(int)getMetadata(dead,"railgun");
		getServer().getScheduler().cancelTask(id);
	}
	// This is how railgun is launched
	@EventHandler
	public void onPotionSplash(PotionSplashEvent ev){
		boolean found=false;
		boolean instantLaunch=false;
		for(PotionEffect ef:ev.getPotion().getEffects()){
			if(ef.getType().equals(PotionEffectType.HEAL)){
				found=true;
				if(ef.getAmplifier()>0) {
					instantLaunch = true;
				}
				break;
			}
		}
		if(!found)
			return;
		boolean done=false;
		for(Entity en:ev.getAffectedEntities()) {
			if (!(en instanceof Player))
				continue;
			Player pl = (Player) en;
			if (!pl.isOp())
				continue;
			if (instantLaunch){
				launchRailgun(pl);
			}else{
				ItemStack railgun = new ItemStack(Material.ENDER_EYE, 1);
				ItemMeta rgmeta = railgun.getItemMeta();
				rgmeta.setDisplayName("Railgun");
				rgmeta.addEnchant(Enchantment.SILK_TOUCH, 1, true);
				railgun.setItemMeta(rgmeta);
				pl.getInventory().addItem(railgun);
			}
			break;
		}
	}
}
