package io.github.moulberry.notenoughupdates.compat;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import org.neu.unofficial.util.LegacyItems;

/** Reference vers un item 1.8.9 (id + damage), convertie en item moderne a la demande. */
public record LegacyItem(String id, int damage) {
	public LegacyItem(String id) {
		this(id, 0);
	}

	public Item resolve(int dmg) {
		Identifier modern = Identifier.tryParse(LegacyItems.modernId(id, dmg));
		return modern == null ? net.minecraft.world.item.Items.BARRIER
			: BuiltInRegistries.ITEM.getOptional(modern).orElse(net.minecraft.world.item.Items.BARRIER);
	}
}
