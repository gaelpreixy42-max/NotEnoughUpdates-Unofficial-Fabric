package io.github.moulberry.notenoughupdates.miscfeatures;

import io.github.moulberry.notenoughupdates.NotEnoughUpdates;
import io.github.moulberry.notenoughupdates.util.Utils;
import net.minecraft.world.item.ItemStack;

/** Raccourci vers /bz ou /ahs pour l'objet survole (version simplifiee : sans la verification du cookie). */
public class AhBzKeybind {
	public static void onKeyPressed(ItemStack hoveredStack) {
		if (hoveredStack == null || hoveredStack.isEmpty()) return;
		String name = Utils.cleanColour(org.neu.unofficial.util.LegacyText.toLegacy(hoveredStack.getHoverName())).trim();
		String internalName = NotEnoughUpdates.INSTANCE.manager.createItemResolutionQuery()
			.withItemStack(hoveredStack).resolveInternalName();
		if (internalName != null && NotEnoughUpdates.INSTANCE.manager.auctionManager.getBazaarInfo(internalName) != null) {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/bz " + name);
		} else {
			NotEnoughUpdates.INSTANCE.sendChatMessage("/ahs " + name);
		}
	}
}
