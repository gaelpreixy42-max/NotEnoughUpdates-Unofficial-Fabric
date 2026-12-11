package io.github.moulberry.notenoughupdates.compat;

import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

/** Equivalent des accesseurs Mixin de l'original, sans mixin : dessin d'un emplacement et test de survol. */
public final class AccessorGuiContainer {
	private final AbstractContainerScreen<?> screen;

	private AccessorGuiContainer(AbstractContainerScreen<?> screen) {
		this.screen = screen;
	}

	public static AccessorGuiContainer of(Object screen) {
		return new AccessorGuiContainer((AbstractContainerScreen<?>) screen);
	}

	/** Dessine l'objet de l'emplacement a sa position propre (le decalage est applique par l'appelant). */
	public void doDrawSlot(Slot slot) {
		Utils.drawItemStack(slot.getItem().isEmpty() ? null : slot.getItem(), slot.x, slot.y);
	}

	public boolean doIsMouseOverSlot(Slot slot, int mouseX, int mouseY) {
		int mx = mouseX - screen.leftPos;
		int my = mouseY - screen.topPos;
		return mx >= slot.x - 1 && mx < slot.x + 17 && my >= slot.y - 1 && my < slot.y + 17;
	}
}
