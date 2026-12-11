package io.github.moulberry.notenoughupdates.compat;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import java.util.Locale;

/**
 * Remplace net.minecraft.client.settings.KeyBinding pour les touches de NEU. Chaque touche est enregistree dans le menu
 * « Controles » de Minecraft. Le code retourne suit la convention de l'original : positif = touche clavier (codes GLFW),
 * negatif = bouton de souris (-100 + bouton), 0 = non assignee.
 */
public class KeyBinding {
	public static final KeyMapping.Category CATEGORY =
		KeyMapping.Category.register(Identifier.fromNamespaceAndPath("neuunofficial", "main"));

	public final String description;
	public final String category;
	private final KeyMapping mapping;

	public KeyBinding(String description, int keyCode, String category) {
		this.description = description;
		this.category = category;
		String id = "key.neuunofficial." + description.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
		if (keyCode < 0) {
			mapping = new KeyMapping(id, InputConstants.Type.MOUSE, InputCompat.toNativeButton(keyCode + 100), CATEGORY);
		} else {
			mapping = new KeyMapping(id, InputCompat.keyboardType(),
				keyCode == 0 ? InputConstants.UNKNOWN.getValue() : InputCompat.toNativeKey(keyCode), CATEGORY);
		}
		KeyMappingHelper.registerKeyMapping(mapping);
	}

	public int getKeyCode() {
		if (mapping.isUnbound()) return 0;
		InputConstants.Key key = mapping.key;
		if (key.getType() == InputConstants.Type.MOUSE) return InputCompat.fromNativeButton(key.getValue()) - 100;
		return InputCompat.fromNativeKey(key.getValue());
	}

	public void setKeyCode(int c) {
		// La touche se change dans le menu Controles de Minecraft.
	}
}
