package io.github.moulberry.notenoughupdates.util;

public final class RepoNotifications {
	private RepoNotifications() {}

	public static void showOutdated(String missingFile) {
		Utils.showOutdatedRepoNotification(missingFile, null);
	}
}
