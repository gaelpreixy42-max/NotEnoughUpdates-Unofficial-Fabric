package org.neu.unofficial.gui;

import io.github.moulberry.notenoughupdates.overlays.SearchOverlayScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.neu.unofficial.SearchBridge;

/** Ecran hote d un overlay de recherche ouvert cote client (commandes /ahs /bzs /recipe ou clic sur le bouton Search). */
public class SearchHostScreen extends Screen {
	public final SearchOverlayScreen overlay;

	public SearchHostScreen(SearchOverlayScreen overlay) {
		super(Component.literal("Search"));
		this.overlay = overlay;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTicks) {
		SearchBridge.render(overlay, g, mouseX, mouseY);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		SearchBridge.mouse(overlay, event.x(), event.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(event), true);
		return true;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		SearchBridge.mouse(overlay, event.x(), event.y(), io.github.moulberry.notenoughupdates.compat.InputCompat.button(event), false);
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		SearchBridge.key(overlay, io.github.moulberry.notenoughupdates.compat.InputCompat.key(event));
		return true;
	}

	@Override
	public boolean charTyped(CharacterEvent event) {
		SearchBridge.chr(overlay, event.codepoint());
		return true;
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		// La fermeture est geree par l overlay (close / escFullClose) pour envoyer la commande de recherche.
		SearchBridge.key(overlay, io.github.moulberry.notenoughupdates.compat.Keyboard.KEY_ESCAPE);
	}

	@Override
	public void removed() {
		SearchBridge.deactivate(overlay);
	}
}
