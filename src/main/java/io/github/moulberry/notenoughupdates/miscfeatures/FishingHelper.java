/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.miscfeatures;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.SpecialColour;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.gizmos.TextGizmo;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Port de FishingHelper : detection des poissons qui arrivent (chaine de particules de sillage), avertissement,
 * sons, minuteur de peche et particules personnalisees. Port 26.x : le rendu se fait par gizmos (texte flottant
 * au-dessus du flotteur) au lieu de la texture « ! », et les particules sont interceptees via
 * dev.sbbs.mixin.ClientLevelParticleMixin.
 */
public class FishingHelper {
	private static final FishingHelper INSTANCE = new FishingHelper();

	public static FishingHelper getInstance() {
		return INSTANCE;
	}

	public static class WakeChain {
		public int particleNum = 0;
		public long lastUpdate;
		public double currentAngle;
		public double currentX;
		public double currentZ;
		public final HashMap<Integer, Double> distances = new HashMap<>();

		public WakeChain(long lastUpdate, double currentAngle, double currentX, double currentZ) {
			this.lastUpdate = lastUpdate;
			this.currentAngle = currentAngle;
			this.currentX = currentX;
			this.currentZ = currentZ;
		}
	}

	public enum PlayerWarningState {NOTHING, FISH_INCOMING, FISH_HOOKED}

	public PlayerWarningState warningState = PlayerWarningState.NOTHING;
	private int hookedWarningStateTicks = 0;

	public final HashMap<Integer, FishingHook> hookEntities = new HashMap<>();
	public final HashMap<WakeChain, List<Integer>> chains = new HashMap<>();

	private long lastCastRodMillis = 0;
	private int pingDelayTicks = 0;
	private final List<Integer> pingDelayList = new ArrayList<>();
	private int buildupSoundDelay = 0;
	private boolean playedSound = false;
	private boolean spawning = false;
	private Object lastLevel = null;
	private int tickCounter = 0;

	public static void register() {
		LevelRenderEvents.BEFORE_GIZMOS.register(INSTANCE::render);
		UseItemCallback.EVENT.register((player, level, hand) -> {
			if (level.isClientSide() && player == Minecraft.getInstance().player
				&& player.getItemInHand(hand).is(Items.FISHING_ROD)) {
				long now = System.currentTimeMillis();
				if (now - INSTANCE.lastCastRodMillis > 500) INSTANCE.lastCastRodMillis = now;
			}
			return InteractionResult.PASS;
		});
	}

	private void playSound(boolean pling, float pitch, float volume) {
		var mc = Minecraft.getInstance();
		if (pling) {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_PLING.value(), pitch, volume));
		} else {
			mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, pitch, volume));
		}
	}

	private void render(LevelRenderContext context) {
		var mc = Minecraft.getInstance();
		if (mc.player == null) return;
		FishingHook hook = mc.player.fishing;
		if (hook == null || hook.isRemoved()) return;

		var cfg = NotEnoughUpdates.INSTANCE.config.fishing;
		Vec3 base = hook.position().add(0, 0.5, 0);
		float baseHeight = 0;

		boolean warn = warningState != PlayerWarningState.NOTHING
			&& !(warningState == PlayerWarningState.FISH_INCOMING && !cfg.incomingFishWarning)
			&& !(warningState == PlayerWarningState.FISH_HOOKED && !cfg.incomingFishWarningR);
		if (warn) {
			int colour = warningState == PlayerWarningState.FISH_HOOKED ? 0xFFFF5555 : 0xFFFFAA00;
			Gizmos.billboardText("!", base.add(0, 0.9, 0),
				TextGizmo.Style.forColorAndCentered(colour).withScale(1.6f)).setAlwaysOnTop();
			baseHeight = 0.45f;
		}

		if (cfg.fishingTimer) {
			float seconds = hook.tickCount / 20F;
			float maxSlugTime = 20;
			PetInfoOverlay.Pet pet = PetInfoOverlay.getCurrentPet();
			if (cfg.enableSlugCheck && pet != null && pet.petLevel != null && pet.petType.equalsIgnoreCase("slug")) {
				maxSlugTime = (float) (maxSlugTime * (1 - 0.005 * pet.petLevel.getCurrentLevel()));
			}
			int colour;
			if (seconds >= maxSlugTime) {
				colour = SpecialColour.specialToChromaRGB(cfg.fishingTimerColor30SecPlus);
				if (cfg.fishingSound30Sec && !playedSound) {
					playSound(false, 2f, 1f);
					playedSound = true;
				}
			} else {
				colour = SpecialColour.specialToChromaRGB(cfg.fishingTimerColor);
				playedSound = false;
			}
			Gizmos.billboardText(String.format("%.02fs", seconds), base.add(0, 0.35 + baseHeight, 0),
				TextGizmo.Style.forColorAndCentered(colour | 0xFF000000).withScale(0.8f)).setAlwaysOnTop();
		}
	}

	private double calculateAngleFromOffsets(double xOffset, double zOffset) {
		double angleX = Math.toDegrees(Math.acos(xOffset / 0.04f));
		double angleZ = Math.toDegrees(Math.asin(zOffset / 0.04f));
		if (xOffset < 0) angleZ = 180 - angleZ;
		if (zOffset < 0) angleX = 360 - angleX;
		angleX %= 360;
		angleZ %= 360;
		if (angleX < 0) angleX += 360;
		if (angleZ < 0) angleZ += 360;
		double dist = angleX - angleZ;
		if (dist < -180) dist += 360;
		if (dist > 180) dist -= 360;
		return angleZ + dist / 2;
	}

	private boolean checkAngleWithinRange(double angle1, double angle2, double range) {
		double dist = Math.abs(angle1 - angle2);
		if (dist > 180) dist = 360 - dist;
		return dist <= range;
	}

	private enum HookPossibleRet {NOT_POSSIBLE, EITHER, ANGLE1, ANGLE2}

	private HookPossibleRet isHookPossible(FishingHook hook, double px, double py, double pz, double angle1, double angle2) {
		double dY = py - hook.getY();
		double tolerance = 0.5F;
		var level = hook.level();
		for (int i = -2; i < 2; i++) {
			var state = level.getBlockState(BlockPos.containing(px, py + i, pz));
			if (!state.getFluidState().isEmpty()) tolerance = 2.0F;
		}
		if (Math.abs(dY) > tolerance) return HookPossibleRet.NOT_POSSIBLE;

		double dX = px - hook.getX();
		double dZ = pz - hook.getZ();
		double dist = Math.sqrt(dX * dX + dZ * dZ);
		if (dist < 0.2) return HookPossibleRet.EITHER;

		float angleAllowance = (float) Math.toDegrees(Math.atan2(0.03125f, dist)) * 1.5f;
		float angleHook = (float) Math.toDegrees(Math.atan2(dX, dZ));
		angleHook %= 360;
		if (angleHook < 0) angleHook += 360;
		if (checkAngleWithinRange(angle1, angleHook, angleAllowance)) return HookPossibleRet.ANGLE1;
		if (checkAngleWithinRange(angle2, angleHook, angleAllowance)) return HookPossibleRet.ANGLE2;
		return HookPossibleRet.NOT_POSSIBLE;
	}

	private static final float ZERO_PITCH = 1.0f;
	private static final float MAX_PITCH = 0.1f;
	private static final float MAX_DISTANCE = 5f;

	private float calculatePitchFromDistance(float d) {
		if (d < 0.1f) d = 0.1f;
		if (d > MAX_DISTANCE) d = MAX_DISTANCE;
		return 1 / (d + (1 / (ZERO_PITCH - MAX_PITCH))) * (1 - d / MAX_DISTANCE) + MAX_PITCH;
	}

	/** Appele a chaque tick client (fin). */
	public void tick() {
		var mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return;
		if (lastLevel != mc.level) {
			lastLevel = mc.level;
			hookEntities.clear();
			chains.clear();
		}
		var cfg = NotEnoughUpdates.INSTANCE.config.fishing;

		// Suivi des flotteurs (remplace les hooks spawnEntity / removeEntity de l'original)
		Set<Integer> present = new HashSet<>();
		for (Entity e : mc.level.entitiesForRendering()) {
			if (e instanceof FishingHook h && !h.isRemoved()) {
				present.add(h.getId());
				if (hookEntities.put(h.getId(), h) == null && h.getPlayerOwner() == mc.player) {
					long delay = System.currentTimeMillis() - lastCastRodMillis;
					if (delay > 0 && delay < 500) {
						if (delay > 300) delay = 300;
						pingDelayList.add(0, (int) delay);
					}
				}
			}
		}
		hookEntities.keySet().retainAll(present);

		if (buildupSoundDelay > 0) buildupSoundDelay--;

		if (cfg.incomingFishWarning || cfg.incomingFishWarningR) {
			FishingHook own = mc.player.fishing;
			if (own != null && !pingDelayList.isEmpty()) {
				while (pingDelayList.size() > 5) pingDelayList.remove(pingDelayList.size() - 1);
				int total = 0;
				for (int d : pingDelayList) total += d;
				pingDelayTicks = (int) Math.floor(total / pingDelayList.size() / 50f);
			}
			if (hookedWarningStateTicks > 0) {
				hookedWarningStateTicks--;
				warningState = PlayerWarningState.FISH_HOOKED;
			} else {
				warningState = PlayerWarningState.NOTHING;
				if (own != null) {
					for (Map.Entry<WakeChain, List<Integer>> entry : chains.entrySet()) {
						if (entry.getKey().particleNum >= 3 && entry.getValue().contains(own.getId())) {
							warningState = PlayerWarningState.FISH_INCOMING;
							break;
						}
					}
				}
			}
		}

		if (tickCounter++ >= 20) {
			tickCounter = 0;
			long now = System.currentTimeMillis();
			chains.keySet().removeIf(c -> {
				List<Integer> l = chains.get(c);
				return now - c.lastUpdate > 200 || l.isEmpty() || Collections.disjoint(l, hookEntities.keySet());
			});
		}
	}

	private boolean isOwn(FishingHook hook) {
		return hook != null && hook.getPlayerOwner() == Minecraft.getInstance().player;
	}

	private void addChain(List<Integer> possible, double angle, double x, double z, long now) {
		WakeChain chain = new WakeChain(now, angle, x, z);
		for (int id : possible) {
			FishingHook e = hookEntities.get(id);
			if (e != null && !e.isRemoved()) {
				chain.distances.put(id, Math.sqrt((e.getX() - x) * (e.getX() - x) + (e.getZ() - z) * (e.getZ() - z)));
			}
		}
		chains.put(chain, possible);
	}

	/** Appele par le mixin de particules. Retourne true pour annuler la particule d'origine. */
	public boolean onSpawnParticle(ParticleOptions options, double x, double y, double z, double xOffset, double yOffset, double zOffset) {
		if (spawning) return false;
		var mc = Minecraft.getInstance();
		if (mc.player == null || mc.level == null) return false;
		var cfg = NotEnoughUpdates.INSTANCE.config.fishing;
		if (!cfg.hideOtherPlayerAll && !cfg.enableCustomParticles && !cfg.incomingFishWarning && !cfg.incomingFishWarningR) return false;
		if (hookEntities.isEmpty()) return false;

		var type = options.getType();
		boolean lava = type == ParticleTypes.SMOKE || type == ParticleTypes.FLAME;
		if (!(type == ParticleTypes.FISHING || lava) || Math.abs(yOffset - 0.01f) >= 0.001f) return false;

		double angle1 = calculateAngleFromOffsets(xOffset, -zOffset);
		double angle2 = calculateAngleFromOffsets(-xOffset, zOffset);
		List<Integer> possible1 = new ArrayList<>();
		List<Integer> possible2 = new ArrayList<>();

		for (FishingHook hook : hookEntities.values()) {
			if (hook.isRemoved()) continue;
			int id = hook.getId();
			if (possible1.contains(id) || possible2.contains(id)) continue;
			HookPossibleRet ret = isHookPossible(hook, x, y, z, angle1, angle2);
			if (ret == HookPossibleRet.ANGLE1) possible1.add(id);
			else if (ret == HookPossibleRet.ANGLE2) possible2.add(id);
			else if (ret == HookPossibleRet.EITHER) {
				possible1.add(id);
				possible2.add(id);
			}
		}
		if (possible1.isEmpty() && possible2.isEmpty()) return false;

		long now = System.currentTimeMillis();
		boolean isMainPlayer = false;
		boolean foundChain = false;
		FishingHook own = mc.player.fishing;

		for (Map.Entry<WakeChain, List<Integer>> entry : new ArrayList<>(chains.entrySet())) {
			WakeChain chain = entry.getKey();
			if (now - chain.lastUpdate > 200) continue;

			double updateAngle;
			List<Integer> possible;
			if (checkAngleWithinRange(chain.currentAngle, angle1, 16)) {
				possible = possible1;
				updateAngle = angle1;
			} else if (checkAngleWithinRange(chain.currentAngle, angle2, 16)) {
				possible = possible2;
				updateAngle = angle2;
			} else continue;

			if (Collections.disjoint(entry.getValue(), possible)) continue;
			HashSet<Integer> newHooks = new HashSet<>();

			for (int id : possible) {
				if (!entry.getValue().contains(id) || !chain.distances.containsKey(id)) continue;
				FishingHook entity = hookEntities.get(id);
				if (entity == null || entity.isRemoved()) continue;

				double oldDistance = chain.distances.get(id);
				double dX = entity.getX() - x;
				double dZ = entity.getZ() - z;
				double newDistance = Math.sqrt(dX * dX + dZ * dZ);
				double delta = oldDistance - newDistance;

				if (newDistance < 0.2 || (delta > -0.1 && delta < 0.3)) {
					if ((cfg.incomingFishWarning || cfg.incomingFishWarningR) && own != null && own.getId() == id && chain.particleNum > 3) {
						float lavaOffset = type == ParticleTypes.SMOKE ? 0.03f : 0.1f;
						if (newDistance <= 0.2f + lavaOffset * pingDelayTicks && cfg.incomingFishWarningR) {
							if (cfg.incomingFishHookedSounds && hookedWarningStateTicks <= 0) {
								float vol = Math.min(1f, cfg.incomingFishHookedSoundsVol / 100f);
								if (vol > 0) playSound(true, 2f, vol);
							}
							hookedWarningStateTicks = 12;
						} else if (newDistance >= 0.4f + 0.1f * pingDelayTicks && cfg.incomingFishWarning) {
							if (cfg.incomingFishIncSounds && buildupSoundDelay <= 0) {
								float vol = Math.min(1f, cfg.incomingFishIncSoundsVol / 100f);
								if (vol > 0) {
									playSound(true, calculatePitchFromDistance((float) newDistance - (0.3f + 0.1f * pingDelayTicks)), vol);
									buildupSoundDelay = 4;
								}
							}
						}
					}
					chain.distances.put(id, newDistance);
					newHooks.add(id);
				}
			}
			if (newHooks.isEmpty()) continue;

			entry.getValue().retainAll(newHooks);
			chain.distances.keySet().retainAll(newHooks);
			for (int i : entry.getValue()) {
				if (isOwn(hookEntities.get(i))) {
					isMainPlayer = true;
					break;
				}
			}
			chain.lastUpdate = now;
			chain.particleNum++;
			chain.currentAngle = updateAngle;
			foundChain = true;
		}

		if (!foundChain) {
			possible1.removeAll(possible2);
			if (!possible1.isEmpty()) {
				for (int i : possible1) if (isOwn(hookEntities.get(i))) { isMainPlayer = true; break; }
				addChain(possible1, angle1, x, z, now);
			} else if (!possible2.isEmpty()) {
				for (int i : possible2) if (isOwn(hookEntities.get(i))) { isMainPlayer = true; break; }
				addChain(possible2, angle2, x, z, now);
			}
		}

		int typeI;
		String colourStr;
		if (isMainPlayer) {
			typeI = cfg.yourParticleType;
			colourStr = cfg.yourParticleColour;
		} else if (cfg.hideOtherPlayerAll) {
			return true;
		} else {
			typeI = cfg.otherParticleType;
			colourStr = cfg.otherParticleColour;
		}

		if (!cfg.enableCustomParticles) return false;
		int argb = SpecialColour.specialToChromaRGB(colourStr);
		if (typeI == 0) return false;
		if (typeI == 1) return true;

		var rng = mc.level.getRandom();
		var particleSetting = mc.options.particles().get();
		int ps = particleSetting.ordinal();
		if (ps == 1 && rng.nextInt(3) == 0) return true;
		if (ps >= 2) return true;

		Vec3 cam = mc.player.position();
		if (cam.distanceToSqr(x, y, z) < 32 * 32) {
			boolean customColour = false;
			double yVel = 0;
			ParticleOptions out = null;
			switch (typeI) {
				case 2 -> { out = ParticleTypes.FIREWORK; yVel = 0.05; }
				case 3, 4 -> { out = new DustParticleOptions(argb & 0xFFFFFF, 1f); customColour = true; }
				case 5 -> { out = ParticleTypes.FLAME; yVel = 0.015; }
				case 6 -> { out = ParticleTypes.CRIT; yVel = 0.05; }
				case 7 -> { out = ParticleTypes.ENCHANTED_HIT; yVel = 0.05; }
				default -> { }
			}
			if (out == null) return true;
			if (customColour && ((argb >> 24) & 0xFF) < 10) return true;
			spawning = true;
			try {
				mc.level.addParticle(out, x, y, z, Math.random() * 0.02 - 0.01, yVel, Math.random() * 0.02 - 0.01);
			} finally {
				spawning = false;
			}
		}
		return true;
	}
}
