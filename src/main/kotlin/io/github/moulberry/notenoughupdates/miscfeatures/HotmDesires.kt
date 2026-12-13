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

package io.github.moulberry.notenoughupdates.miscfeatures

import com.google.gson.annotations.Expose
import io.github.moulberry.notenoughupdates.NotEnoughUpdates
import io.github.moulberry.notenoughupdates.miscfeatures.tablisttutorial.TablistAPI
import io.github.moulberry.notenoughupdates.util.SBInfo
import io.github.moulberry.notenoughupdates.util.Utils
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.inventory.ContainerScreen
import net.minecraft.core.component.DataComponents
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.component.ItemLore
import java.util.Locale

/** « Powder TODOs » : retient l'amelioration HotM visee et previent quand la poudre suffit. */
object HotmDesires {
    private val requirement = Regex("([0-9,]+) .* Powder")
    private val poor = Regex("You don't have enough (.*) Powder!")
    private val tabLine = Regex(" *(.*): ([0-9,]+)")
    private val lastPowder = mutableMapOf<String, Int>()
    private var ticks = 0

    data class Desire(
        @field:Expose val name: String,
        @field:Expose val powderRequirement: Int,
    )

    private val desires: MutableMap<String, Desire>?
        get() = NotEnoughUpdates.INSTANCE.config.profileSpecific?.hotmDesires

    private fun isEnabled() = NotEnoughUpdates.INSTANCE.config.mining.powderTodo

    @JvmStatic
    fun wantsPowderInfo(): Boolean = isEnabled() && desires?.isNotEmpty() == true

    @JvmStatic
    fun appendDesireForType(type: String): String {
        val desire = desires?.get(type) ?: return ""
        return "\u00a77/\u00a7c" + String.format(Locale.US, "%,d", desire.powderRequirement)
    }

    /** Appele a chaque tick ; la tab list est relue une fois par seconde. */
    @JvmStatic
    fun tick() {
        if (++ticks % 20 != 0 || !isEnabled()) return
        val map = desires ?: return
        if (map.isEmpty() || SBInfo.getInstance().getLocation() !in setOf("mining_3", "crystal_hollows", "mineshaft")) return
        for (line in TablistAPI.getWidgetLines(TablistAPI.WidgetNames.POWDER)) {
            val match = tabLine.matchEntire(Utils.cleanColour(line)) ?: continue
            val kind = match.groupValues[1]
            val count = match.groupValues[2].replace(",", "").toIntOrNull() ?: continue
            if (lastPowder[kind] == count) continue
            lastPowder[kind] = count
            val goal = map[kind] ?: continue
            if (goal.powderRequirement > count) continue
            map.remove(kind)
            val message = Component.literal("\u00a7e[NEU] You have enough $kind powder to upgrade ${goal.name}\u00a7e!")
                .withStyle {
                    it.withClickEvent(ClickEvent.RunCommand("/hotm")).withHoverEvent(
                        HoverEvent.ShowText(Component.literal("\u00a7eClick to open your Heart of the Mountain to select the next upgrade."))
                    )
                }
            Minecraft.getInstance().player?.sendSystemMessage(message)
        }
    }

    private fun hotmScreen(): ContainerScreen? {
        val screen = Minecraft.getInstance().gui.screen() as? ContainerScreen ?: return null
        return screen.takeIf { Utils.cleanColour(it.title.string) == "Heart of the Mountain" }
    }

    private fun lore(stack: ItemStack): List<String> =
        stack.getOrDefault(DataComponents.LORE, ItemLore.EMPTY).lines().map { Utils.cleanColour(it.string) }

    /** Clic sur une amelioration trop chere : elle devient (ou cesse d'etre) l'objectif. Le clic n'est pas bloque. */
    @JvmStatic
    fun onContainerInput(containerId: Int, slot: Int) {
        if (!isEnabled()) return
        val screen = hotmScreen() ?: return
        if (screen.menu.containerId != containerId || slot < 0 || slot >= screen.menu.slots.size) return
        val stack = screen.menu.getSlot(slot).item
        if (stack.isEmpty) return
        val lines = lore(stack)
        val kind = poor.matchEntire(lines.lastOrNull() ?: return)?.groupValues?.get(1) ?: return
        val needed = lines.firstNotNullOfOrNull { requirement.matchEntire(it)?.groupValues?.get(1) }
            ?.replace(",", "")?.toIntOrNull() ?: return
        val map = desires ?: return
        val name = stack.hoverName.string
        if (map[kind]?.name != name) map[kind] = Desire(name, needed) else map.remove(kind)
        lastPowder.remove(kind)
    }

    @JvmStatic
    fun onTooltip(stack: ItemStack, lines: MutableList<Component>) {
        if (!isEnabled() || hotmScreen() == null) return
        val name = stack.hoverName.string
        if (desires?.values?.any { it.name == name } != true) return
        lines.add(Component.literal("\u00a7e[NEU] Selected this perk as your next goal."))
        lines.add(Component.literal("\u00a7e[NEU] Click again to deselect."))
    }
}
