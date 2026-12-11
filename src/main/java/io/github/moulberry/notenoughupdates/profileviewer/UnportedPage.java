package io.github.moulberry.notenoughupdates.profileviewer;

import io.github.moulberry.notenoughupdates.util.Utils;

/** Page pas encore portee depuis l'original. */
public class UnportedPage extends GuiProfileViewerPage {
	private final GuiProfileViewer.ProfileViewerPage page;

	public UnportedPage(GuiProfileViewer instance, GuiProfileViewer.ProfileViewerPage page) {
		super(instance);
		this.page = page;
	}

	@Override
	public void drawPage(int mouseX, int mouseY, float partialTicks) {
		Utils.drawStringCentered(
			"§eCette page (" + page.name().toLowerCase() + ") n'est pas encore portee.",
			GuiProfileViewer.getGuiLeft() + getInstance().sizeX / 2f,
			GuiProfileViewer.getGuiTop() + 101, true, 0
		);
	}
}
