package io.github.moulberry.notenoughupdates.commands.help;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.options.NEUConfig;
import io.github.notenoughupdates.moulconfig.common.MyResourceLocation;
import io.github.notenoughupdates.moulconfig.gui.GuiComponent;
import io.github.notenoughupdates.moulconfig.gui.GuiContext;
import io.github.notenoughupdates.moulconfig.gui.GuiElementComponent;
import io.github.notenoughupdates.moulconfig.gui.MoulConfigEditor;
import io.github.notenoughupdates.moulconfig.platform.MoulConfigScreenComponent;
import io.github.notenoughupdates.moulconfig.processor.ConfigProcessorDriver;
import io.github.notenoughupdates.moulconfig.processor.MoulConfigProcessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Port de SettingsCommand (/neu, /neusettings) : ouvre le menu de reglages MoulConfig.
 * TODO(config) : l'original ajoute un processeur qui bloque certaines options (EnforcedConfigValues), un editeur
 * pour ConfigVersionDisplay et la categorie « apiData » verrouillee par l'IQTest ; ils reviendront avec ces modules.
 */
public class SettingsCommand {
	public static MoulConfigEditor<NEUConfig> lastEditor = null;

	static {
		io.github.notenoughupdates.moulconfig.GuiTextures.setTextureRoot(
			new MyResourceLocation("notenoughupdates", "core"));
	}

	public static Screen createConfigScreen(String search) {
		MoulConfigEditor<NEUConfig> editor = createConfigElement(search);
		return new MoulConfigScreenComponent(
			Component.literal("NotEnoughUpdates"),
			new GuiContext(new GuiElementComponent(editor)),
			null
		);
	}

	public static MoulConfigEditor<NEUConfig> createConfigElement(String search) {
		NEUConfig config = NotEnoughUpdates.INSTANCE.config;
		MoulConfigProcessor<NEUConfig> processor = MoulConfigProcessor.withDefaults(config);
		new ConfigProcessorDriver(processor).processConfig(config);
		MoulConfigEditor<NEUConfig> editor = new MoulConfigEditor<>(processor);
		editor.search(search);
		lastEditor = editor;
		return editor;
	}

	public static void open(String search) {
		Minecraft mc = Minecraft.getInstance();
		mc.execute(() -> mc.setScreenAndShow(createConfigScreen(search)));
	}
}
