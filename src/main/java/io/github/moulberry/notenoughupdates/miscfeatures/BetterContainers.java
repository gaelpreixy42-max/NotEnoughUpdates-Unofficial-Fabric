/*
 * Copyright (C) 2022 NotEnoughUpdates contributors
 *
 * This file is part of NotEnoughUpdates.
 *
 * NotEnoughUpdates is free software: you can redistribute it
 * and/or modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation, either
 * version 3 of the License, or (at your option) any later version.
 *
 * NotEnoughUpdates is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with NotEnoughUpdates. If not, see <https://www.gnu.org/licenses/>.
 */
package io.github.moulberry.notenoughupdates.miscfeatures;

/** Seule la table des textures connectees (CTM) est portee ; le reste de BetterContainers viendra avec les menus ameliores. */
public class BetterContainers {
	public static int getCTMIndex(
		boolean up,
		boolean right,
		boolean down,
		boolean left,
		boolean upleft,
		boolean upright,
		boolean downright,
		boolean downleft
	) {
		if (up && right && down && left) {
			if (upleft && upright && downright && downleft) {
				return 26;
			} else if (upleft && upright && downright && !downleft) {
				return 33;
			} else if (upleft && upright && !downright && downleft) {
				return 32;
			} else if (upleft && upright && !downright && !downleft) {
				return 11;
			} else if (upleft && !upright && downright && downleft) {
				return 44;
			} else if (upleft && !upright && downright && !downleft) {
				return 35;
			} else if (upleft && !upright && !downright && downleft) {
				return 10;
			} else if (upleft && !upright && !downright && !downleft) {
				return 20;
			} else if (!upleft && upright && downright && downleft) {
				return 45;
			} else if (!upleft && upright && downright && !downleft) {
				return 23;
			} else if (!upleft && upright && !downright && downleft) {
				return 34;
			} else if (!upleft && upright && !downright && !downleft) {
				return 8;
			} else if (!upleft && !upright && downright && downleft) {
				return 22;
			} else if (!upleft && !upright && downright && !downleft) {
				return 9;
			} else if (!upleft && !upright && !downright && downleft) {
				return 21;
			} else {
				return 46;
			}
		} else if (up && right && down && !left) {
			if (!upright && !downright) {
				return 6;
			} else if (!upright) {
				return 28;
			} else if (!downright) {
				return 30;
			} else {
				return 25;
			}
		} else if (up && right && !down && left) {
			if (!upleft && !upright) {
				return 18;
			} else if (!upleft) {
				return 40;
			} else if (!upright) {
				return 42;
			} else {
				return 38;
			}
		} else if (up && right && !down && !left) {
			if (!upright) {
				return 16;
			} else {
				return 37;
			}
		} else if (up && !right && down && left) {
			if (!upleft && !downleft) {
				return 19;
			} else if (!upleft) {
				return 43;
			} else if (!downleft) {
				return 41;
			} else {
				return 27;
			}
		} else if (up && !right && down && !left) {
			return 24;
		} else if (up && !right && !down && left) {
			if (!upleft) {
				return 17;
			} else {
				return 39;
			}
		} else if (up && !right && !down && !left) {
			return 36;
		} else if (!up && right && down && left) {
			if (!downleft && !downright) {
				return 7;
			} else if (!downleft) {
				return 31;
			} else if (!downright) {
				return 29;
			} else {
				return 14;
			}
		} else if (!up && right && down && !left) {
			if (!downright) {
				return 4;
			} else {
				return 13;
			}
		} else if (!up && right && !down && left) {
			return 2;
		} else if (!up && right && !down && !left) {
			return 1;
		} else if (!up && !right && down && left) {
			if (!downleft) {
				return 5;
			} else {
				return 15;
			}
		} else if (!up && !right && down && !left) {
			return 12;
		} else if (!up && !right && !down && left) {
			return 3;
		} else {
			return 0;
		}
	}
}
