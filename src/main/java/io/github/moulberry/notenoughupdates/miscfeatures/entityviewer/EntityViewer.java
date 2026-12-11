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


package io.github.moulberry.notenoughupdates.miscfeatures.entityviewer;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import org.neu.unofficial.util.LegacyText;
import org.neu.unofficial.util.NeuItemStacks;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Port allege d'EntityViewer : construit une entite d'affichage (type + modificateurs equipment/age/name)
 * et la dessine dans l'interface avec le rendu vanilla du menu inventaire.
 */
public class EntityViewer {
	private static final Map<String, EntityType<?>> VALID = new HashMap<>();
	private static final java.util.Set<Identifier> LOADED_SKINS = new java.util.HashSet<>();

	static {
		VALID.put("Zombie", EntityTypes.ZOMBIE);
		VALID.put("Chicken", EntityTypes.CHICKEN);
		VALID.put("Slime", EntityTypes.SLIME);
		VALID.put("Wolf", EntityTypes.WOLF);
		VALID.put("Skeleton", EntityTypes.SKELETON);
		VALID.put("Creeper", EntityTypes.CREEPER);
		VALID.put("Ocelot", EntityTypes.OCELOT);
		VALID.put("Blaze", EntityTypes.BLAZE);
		VALID.put("Rabbit", EntityTypes.RABBIT);
		VALID.put("Sheep", EntityTypes.SHEEP);
		VALID.put("Horse", EntityTypes.HORSE);
		VALID.put("Eisengolem", EntityTypes.IRON_GOLEM);
		VALID.put("Silverfish", EntityTypes.SILVERFISH);
		VALID.put("Witch", EntityTypes.WITCH);
		VALID.put("Endermite", EntityTypes.ENDERMITE);
		VALID.put("Snowman", EntityTypes.SNOW_GOLEM);
		VALID.put("Villager", EntityTypes.VILLAGER);
		VALID.put("Guardian", EntityTypes.GUARDIAN);
		VALID.put("ArmorStand", EntityTypes.ARMOR_STAND);
		VALID.put("Squid", EntityTypes.SQUID);
		VALID.put("Bat", EntityTypes.BAT);
		VALID.put("Spider", EntityTypes.SPIDER);
		VALID.put("CaveSpider", EntityTypes.CAVE_SPIDER);
		VALID.put("Pigman", EntityTypes.ZOMBIFIED_PIGLIN);
		VALID.put("Ghast", EntityTypes.GHAST);
		VALID.put("MagmaCube", EntityTypes.MAGMA_CUBE);
		VALID.put("Wither", EntityTypes.WITHER);
		VALID.put("Enderman", EntityTypes.ENDERMAN);
		VALID.put("Mooshroom", EntityTypes.MOOSHROOM);
		VALID.put("WitherSkeleton", EntityTypes.WITHER_SKELETON);
		VALID.put("Cow", EntityTypes.COW);
		VALID.put("Dragon", EntityTypes.ENDER_DRAGON);
		VALID.put("Pig", EntityTypes.PIG);
		VALID.put("Giant", EntityTypes.GIANT);
		// "Player" : pas de joueur factice en 26.x, remplace par un zombie.
		VALID.put("Player", EntityTypes.MANNEQUIN);
	}

	/** Entite decrite par un fichier JSON de ressources ("@namespace:chemin.json" dans le champ render). */
	public static LivingEntity constructEntity(Identifier resource) {
		try {
			java.io.InputStream stream = openRepoOrResource(resource);
			if (stream == null) return null;
			try (Reader is = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				JsonObject info = NotEnoughUpdates.INSTANCE.manager.gson.fromJson(is, JsonObject.class);
				List<JsonObject> modifiers = new java.util.ArrayList<>();
				if (info.has("modifiers")) for (JsonElement e : info.getAsJsonArray("modifiers")) modifiers.add(e.getAsJsonObject());
				return constructEntity(info.get("entity").getAsString(), modifiers);
			}
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	private static final java.util.concurrent.atomic.AtomicInteger FAKE_ID = new java.util.concurrent.atomic.AtomicInteger(-1_000_000);
	private static final java.util.Set<LivingEntity> BROKEN = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

	public static LivingEntity constructEntity(String name, List<JsonObject> modifiers) {
		EntityType<?> type = VALID.get(name);
		if (type == null) {
			// Nom en CamelCase (TropicalFish, GlowSquid...) -> identifiant du registre.
			String snake = name.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase();
			type = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getOptional(Identifier.withDefaultNamespace(snake)).orElse(null);
		}
		var level = Minecraft.getInstance().level;
		if (type == null || level == null) return null;
		try {
			if (!(type.create(level, EntitySpawnReason.LOAD) instanceof LivingEntity entity)) return null;
			// L'entite n'est jamais ajoutee au monde : sans id, d'autres mods (ex. SkyBlockAddons) plantent en appelant hashCode().
			entity.setId(FAKE_ID.decrementAndGet());
			for (JsonObject modifier : modifiers) applyModifier(entity, modifier);
			return entity;
		} catch (Exception e) {
			e.printStackTrace();
			return null;
		}
	}

	private static void applyModifier(LivingEntity entity, JsonObject info) {
		String type = info.has("type") ? info.get("type").getAsString() : "";
		switch (type) {
			case "equipment" -> {
				equip(entity, EquipmentSlot.MAINHAND, info, "hand");
				equip(entity, EquipmentSlot.HEAD, info, "helmet");
				equip(entity, EquipmentSlot.CHEST, info, "chestplate");
				equip(entity, EquipmentSlot.LEGS, info, "leggings");
				equip(entity, EquipmentSlot.FEET, info, "feet");
			}
			case "age" -> {
				boolean baby = info.has("baby") && info.get("baby").getAsBoolean();
				if (entity instanceof AgeableMob a) a.setBaby(baby);
				else if (entity instanceof Zombie z) z.setBaby(baby);
			}
			case "invisible" -> entity.setInvisible(true);
			case "playerdata" -> applySkin(entity, info);
			case "name" -> entity.setCustomName(LegacyText.toComponent(info.get("name").getAsString()));
			default -> { /* riding, charged, witherdata, horse, playerdata, invisible : non portes */ }
		}
	}

	/** Les chemins "neurepo:..." designent des fichiers du depot NEU-REPO local ; le reste, des ressources. */
	private static java.io.InputStream openRepoOrResource(Identifier id) throws Exception {
		if (id.getNamespace().equals("neurepo")) {
			java.io.File f = new java.io.File(NotEnoughUpdates.INSTANCE.manager.repoLocation, id.getPath());
			return f.exists() ? java.nio.file.Files.newInputStream(f.toPath()) : null;
		}
		var res = Minecraft.getInstance().getResourceManager().getResource(id);
		return res.isEmpty() ? null : res.get().open();
	}

	/** Skin du mannequin : le PNG du depot devient une texture dynamique appliquee comme skin du profil. */
	private static void applySkin(LivingEntity entity, JsonObject info) {
		if (!info.has("skin") || !(entity instanceof net.minecraft.world.entity.decoration.Mannequin)) return;
		try {
			Identifier src = Identifier.parse(info.get("skin").getAsString());
			String name = src.getPath().replaceAll("[^a-z0-9_/.-]", "_").replace(".png", "");
			Identifier skinId = Identifier.fromNamespaceAndPath("notenoughupdates", "neu_skin/" + name);
			Identifier texPath = Identifier.fromNamespaceAndPath("notenoughupdates", "textures/neu_skin/" + name + ".png");
			if (LOADED_SKINS.add(texPath)) {
				try (java.io.InputStream in = openRepoOrResource(src)) {
					if (in == null) return;
					com.mojang.blaze3d.platform.NativeImage img = com.mojang.blaze3d.platform.NativeImage.read(in);
					Minecraft.getInstance().getTextureManager().register(texPath,
						new net.minecraft.client.renderer.texture.DynamicTexture(() -> texPath.toString(), img));
				}
			}
			JsonObject profile = new JsonObject();
			profile.addProperty("texture", skinId.toString());
			var parsed = net.minecraft.world.item.component.ResolvableProfile.CODEC
				.parse(com.mojang.serialization.JsonOps.INSTANCE, profile).result();
			parsed.ifPresent(p -> {
				entity.setComponent(DataComponents.PROFILE, p);
				// L'entite n'est jamais ajoutee au monde, donc jamais tick() : on pose nous-memes le skin resolu.
				try {
					var skin = Minecraft.getInstance().playerSkinRenderCache().getOrDefault(p).playerSkin();
					var f = entity.getClass().getDeclaredField("skin");
					f.setAccessible(true);
					f.set(entity, skin);
				} catch (Throwable t) {
					System.err.println("[NEU] Skin du mob non applique : " + t);
				}
			});
		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	private static void equip(LivingEntity entity, EquipmentSlot slot, JsonObject info, String key) {
		if (!info.has(key)) return;
		ItemStack stack = createItem(info.get(key).getAsString());
		if (stack != null) entity.setItemSlot(slot, stack);
	}

	private static ItemStack createItem(String item) {
		String[] split = item.split("#");
		if (split.length == 2) {
			switch (split[0]) {
				case "SKULL":
					return NeuItemStacks.headFromTexture(split[1]);
				case "LEATHER_LEGGINGS", "LEATHER_HELMET", "LEATHER_CHESTPLATE", "LEATHER_BOOTS": {
					var base = switch (split[0]) {
						case "LEATHER_LEGGINGS" -> Items.LEATHER_LEGGINGS;
						case "LEATHER_HELMET" -> Items.LEATHER_HELMET;
						case "LEATHER_CHESTPLATE" -> Items.LEATHER_CHESTPLATE;
						default -> Items.LEATHER_BOOTS;
					};
					ItemStack s = new ItemStack(base);
					s.set(DataComponents.DYED_COLOR, new DyedItemColor(Integer.parseInt(split[1], 16) & 0xFFFFFF));
					return s;
				}
				default:
					return null;
			}
		}
		JsonObject json = NotEnoughUpdates.INSTANCE.manager.getItemInformation().get(item);
		return json == null ? null : NotEnoughUpdates.INSTANCE.manager.jsonToStack(json);
	}

	/** Dessine l'entite pieds poses en (posX, posY), tete tournee vers la souris (meme signature que l'original). */
	public static void renderEntity(LivingEntity entity, int posX, int posY, int mouseX, int mouseY) {
		if (entity == null || BROKEN.contains(entity)) return;
		try {
		var player = Minecraft.getInstance().player;
		if (player != null) entity.tickCount = player.tickCount;
		float h = Math.max(entity.getBbHeight(), 0.1f);
		float w = Math.max(entity.getBbWidth(), 0.1f);
		int scale = (int) Math.max(5, Math.min(40, 60f / Math.max(h, w)));
		int halfH = (int) (h * scale / 2);
		int cy = posY - halfH;
		InventoryScreen.extractEntityInInventoryFollowsMouse(
			Utils.graphics(), posX - 40, cy - halfH - 4, posX + 40, cy + halfH + 4, scale, 0.0625f, mouseX, mouseY, entity
		);
		} catch (Throwable t) {
			// Un rendu 3D qui echoue (mod tiers, entite invalide) ne doit jamais faire planter le jeu : on arrete de dessiner cette entite.
			BROKEN.add(entity);
			System.err.println("[NEU] Rendu 3D desactive pour une entite : " + t);
		}
	}
}
