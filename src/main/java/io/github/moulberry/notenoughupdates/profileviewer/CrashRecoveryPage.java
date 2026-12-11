package io.github.moulberry.notenoughupdates.profileviewer;

import io.github.moulberry.notenoughupdates.util.Utils;

public class CrashRecoveryPage extends GuiProfileViewerPage {
	private final Exception exception;

	public CrashRecoveryPage(
		GuiProfileViewer instance,
		Exception exception,
		GuiProfileViewer.ProfileViewerPage lastViewedPage
	) {
		super(instance);
		this.exception = exception;
		exception.printStackTrace();
	}

	@Override
	public void drawPage(int mouseX, int mouseY, float partialTicks) {
		float cx = GuiProfileViewer.getGuiLeft() + getInstance().sizeX / 2f;
		int y = GuiProfileViewer.getGuiTop() + 30;
		Utils.drawStringCentered("§cLooks like your profile viewer crashed.", cx, y, true, 0);
		Utils.drawStringCentered("§7" + exception, cx, y + 12, true, 0);
		StackTraceElement[] st = exception.getStackTrace();
		for (int i = 0; i < Math.min(st.length, 8); i++) {
			Utils.drawStringCentered("§8" + st[i], cx, y + 28 + i * 10, true, 0);
		}
	}
}
