package io.github.moulberry.notenoughupdates.miscfeatures.profileviewer;

import io.github.moulberry.notenoughupdates.profileviewer.GuiProfileViewer;
import io.github.moulberry.notenoughupdates.profileviewer.GuiProfileViewerPage;
import io.github.moulberry.notenoughupdates.util.Utils;

/** Page Hoppity : pas encore portee. */
public class HoppityPage extends GuiProfileViewerPage {
	public HoppityPage(GuiProfileViewer instance) {
		super(instance);
	}

	@Override
	public void drawPage(int mouseX, int mouseY, float partialTicks) {
		Utils.drawStringCentered("§eLa page Hoppity n'est pas encore portee.",
			GuiProfileViewer.getGuiLeft() + getInstance().sizeX / 2f, GuiProfileViewer.getGuiTop() + 101, true, 0);
	}
}
