/*
 * Copyright (C) 2022-2026 NotEnoughUpdates contributors and NotEnoughUpdates-Unofficial-Fabric contributors
 *
 * This file is part of NotEnoughUpdates-Unofficial-Fabric, an unofficial and modified port of NotEnoughUpdates
 * to Minecraft 26.x on Fabric. It is not affiliated with Moulberry or the NotEnoughUpdates team.
 *
 * NotEnoughUpdates-Unofficial-Fabric is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates-Unofficial-Fabric is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates-Unofficial-Fabric. If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.moulberry.notenoughupdates.compat;

import io.github.moulberry.notenoughupdates.util.Utils;

/** Version minimale de net.minecraft.client.gui.GuiTextField (1.8.9) : seules les methodes utilisees par NEU. */
public class GuiTextField {
	private String text = "";
	private int cursor = 0;
	private int selectionEnd = 0;
	private int maxLength = 32;
	private boolean focused;
	private boolean canLoseFocus = true;

	public GuiTextField(int id, Object font, int x, int y, int w, int h) {}

	public void setFocused(boolean f) { focused = f; }

	public boolean isFocused() { return focused; }

	public void setCanLoseFocus(boolean b) { canLoseFocus = b; }

	public void setMaxStringLength(int n) { maxLength = n; }

	public String getText() { return text; }

	public void setText(String t) {
		text = t.length() > maxLength ? t.substring(0, maxLength) : t;
		setCursorPositionEnd();
	}

	public int getCursorPosition() { return cursor; }

	public int getSelectionEnd() { return selectionEnd; }

	public void setSelectionPos(int pos) { selectionEnd = Math.max(0, Math.min(text.length(), pos)); }

	public void setCursorPosition(int pos) {
		cursor = Math.max(0, Math.min(text.length(), pos));
		selectionEnd = cursor;
	}

	public void setCursorPositionEnd() { setCursorPosition(text.length()); }

	public void setCursorPositionZero() { setCursorPosition(0); }

	public String getSelectedText() {
		int a = Math.min(cursor, selectionEnd), b = Math.max(cursor, selectionEnd);
		return text.substring(a, b);
	}

	public void writeText(String in) {
		int a = Math.min(cursor, selectionEnd), b = Math.max(cursor, selectionEnd);
		StringBuilder sb = new StringBuilder();
		for (char c : in.toCharArray()) if (c >= 32 && c != 127) sb.append(c);
		String filtered = sb.toString();
		int room = maxLength - (text.length() - (b - a));
		if (filtered.length() > room) filtered = filtered.substring(0, Math.max(0, room));
		text = text.substring(0, a) + filtered + text.substring(b);
		cursor = a + filtered.length();
		selectionEnd = cursor;
	}

	private void delete(int dir) {
		if (!getSelectedText().isEmpty()) { writeText(""); return; }
		if (dir < 0 && cursor > 0) { text = text.substring(0, cursor - 1) + text.substring(cursor); cursor--; }
		else if (dir > 0 && cursor < text.length()) { text = text.substring(0, cursor) + text.substring(cursor + 1); }
		selectionEnd = cursor;
	}

	/**
	 * @param ch caractere saisi (0 pour une touche non imprimable), key code GLFW. Retourne true si le texte a change.
	 */
	public boolean textboxKeyTyped(char ch, int key) {
		boolean ctrl = Keyboard.isKeyDown(Keyboard.KEY_LCONTROL) || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
		boolean shift = Keyboard.isKeyDown(Keyboard.KEY_LSHIFT) || Keyboard.isKeyDown(Keyboard.KEY_RSHIFT);
		String before = text;
		if (ch == 0) {
			if (ctrl && key == Keyboard.KEY_A) { cursor = text.length(); selectionEnd = 0; return false; }
			if (ctrl && key == Keyboard.KEY_C) { Utils.copyToClipboard(getSelectedText()); return false; }
			if (ctrl && key == Keyboard.KEY_V) { writeText(net.minecraft.client.Minecraft.getInstance().keyboardHandler.getClipboard()); return !text.equals(before); }
			if (ctrl && key == Keyboard.KEY_X) { Utils.copyToClipboard(getSelectedText()); writeText(""); return !text.equals(before); }
			switch (key) {
				case Keyboard.KEY_BACK: delete(-1); break;
				case Keyboard.KEY_DELETE: delete(1); break;
				case Keyboard.KEY_LEFT:
					if (shift) cursor = Math.max(0, cursor - 1); else setCursorPosition(Math.min(cursor, selectionEnd) == cursor && cursor == selectionEnd ? cursor - 1 : Math.min(cursor, selectionEnd));
					break;
				case Keyboard.KEY_RIGHT:
					if (shift) cursor = Math.min(text.length(), cursor + 1); else setCursorPosition(Math.max(cursor, selectionEnd) == cursor && cursor == selectionEnd ? cursor + 1 : Math.max(cursor, selectionEnd));
					break;
				case Keyboard.KEY_HOME: if (shift) cursor = 0; else setCursorPositionZero(); break;
				case Keyboard.KEY_END: if (shift) cursor = text.length(); else setCursorPositionEnd(); break;
				default: break;
			}
			return !text.equals(before);
		}
		writeText(String.valueOf(ch));
		return !text.equals(before);
	}
}
