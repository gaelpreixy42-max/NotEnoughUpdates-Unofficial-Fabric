package io.github.moulberry.notenoughupdates.util;

public class Rectangle {
	private final int x, y, width, height;

	public Rectangle(int x, int y, int width, int height) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = height;
	}

	public int getX() { return x; }
	public int getY() { return y; }
	public int getWidth() { return width; }
	public int getHeight() { return height; }

	public boolean contains(int px, int py) {
		return px >= x && px < x + width && py >= y && py < y + height;
	}
}
