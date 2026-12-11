package io.github.moulberry.notenoughupdates.overlays;

import io.github.moulberry.notenoughupdates.core.config.Position;

import java.util.List;
import java.util.function.Supplier;

public abstract class TextTabOverlay extends TextOverlay {
	public TextTabOverlay(
		Position position,
		Supplier<List<String>> dummyStrings,
		Supplier<TextOverlayStyle> styleSupplier
	) {
		super(position, dummyStrings, styleSupplier);
	}

	protected boolean lastTabState = false;

	public void realTick() {
		update();
	}
}
