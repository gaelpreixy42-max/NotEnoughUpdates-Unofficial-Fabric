/*
 * Copyright (C) 2022-2023 NotEnoughUpdates contributors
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

package io.github.moulberry.notenoughupdates.miscgui.customtodos

import io.github.moulberry.notenoughupdates.NotEnoughUpdates
import io.github.moulberry.notenoughupdates.util.TabListUtils
import io.github.moulberry.notenoughupdates.util.SBInfo
import io.github.moulberry.notenoughupdates.util.Utils
import io.github.moulberry.notenoughupdates.miscgui.GuiInvButtonEditor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import java.util.Base64

object CustomTodoHud {

    private fun matchString(todo: CustomTodo, text: String): Boolean {
        return when (todo.triggerMatcher) {
            CustomTodo.TriggerMatcher.REGEX -> runCatching { text.matches(todo.trigger.toRegex()) }.getOrDefault(false)
            CustomTodo.TriggerMatcher.STARTS_WITH -> text.startsWith(todo.trigger)
            CustomTodo.TriggerMatcher.CONTAINS -> text.contains(todo.trigger)
            CustomTodo.TriggerMatcher.EQUALS -> text == todo.trigger
        }
    }

    private fun fire(target: CustomTodo.TriggerTarget, lines: Collection<String>) {
        NotEnoughUpdates.INSTANCE.config.hidden.customTodos.forEach { todo ->
            if (todo.triggerTarget != target || !todo.isValid()) return@forEach
            if (lines.any { matchString(todo, it) }) todo.setDoneNow()
        }
    }

    private var lastSidebar: List<String> = emptyList()
    private var lastTabList: List<String> = emptyList()

    /** Appele a chaque tick client : detecte les changements du scoreboard et de la liste des joueurs. */
    @JvmStatic
    fun onTick() {
        if (NotEnoughUpdates.INSTANCE.config?.hidden?.customTodos.isNullOrEmpty()) return
        val sidebar = SBInfo.readSidebarLines().map { Utils.cleanColour(it) }
        if (sidebar != lastSidebar) {
            lastSidebar = sidebar
            fire(CustomTodo.TriggerTarget.SIDEBAR, sidebar)
        }
        val tab = TabListUtils.getTabList().map { Utils.cleanColour(it) }
        if (tab != lastTabList) {
            val added = tab.filter { it !in lastTabList }
            lastTabList = tab
            fire(CustomTodo.TriggerTarget.TAB_LIST, added)
        }
    }

    /** Messages du chat ou de l'action bar (texte avec codes couleur). */
    @JvmStatic
    fun onMessage(text: String, actionbar: Boolean) {
        if (NotEnoughUpdates.INSTANCE.config?.hidden?.customTodos.isNullOrEmpty()) return
        val clean = Utils.cleanColour(text)
        fire(if (actionbar) CustomTodo.TriggerTarget.ACTIONBAR else CustomTodo.TriggerTarget.CHAT, listOf(clean))
    }

    fun encodeCustomItem(icon: String) = "CUSTOM" + Base64.getEncoder().encodeToString(icon.encodeToByteArray())

    fun decodeCustomItem(customString: String): String {
        require(customString.startsWith("CUSTOM"))
        return Base64.getDecoder().decode(customString.substring(6)).decodeToString()
    }

    private fun colour(index: Int) = "§" + "0123456789abcdef"[index.coerceIn(0, 15)]

    @JvmStatic
    fun processInto(strings: MutableList<String>) {
        val misc = NotEnoughUpdates.INSTANCE.config.miscOverlays
        NotEnoughUpdates.INSTANCE.config.hidden.customTodos
            .filter { it.isEnabledOnCurrentProfile }
            .forEach {
                val readyAt = it.readyAtOnCurrentProfile ?: (System.currentTimeMillis() - 1000L)
                val until = readyAt - System.currentTimeMillis()
                if ((!it.showOnlyWhenReady && it.showWhen > 0) && until - (it.showWhen * 1000) > 0) return@forEach
                if (it.showOnlyWhenReady && until >= 0) return@forEach
                strings.add(
                    encodeCustomItem(it.icon) + ":§3" + it.label + ": " +
                        if (until <= 0) colour(misc.readyColour) + "Ready!"
                        else if (until < 60 * 30 * 1000L) colour(misc.verySoonColour) + Utils.prettyTime(until)
                        else if (until < 60 * 60 * 1000L) colour(misc.soonColour) + Utils.prettyTime(until)
                        else if (until < 3 * 60 * 60 * 1000L) colour(misc.kindaSoonColour) + Utils.prettyTime(until)
                        else colour(misc.defaultColour) + Utils.prettyTime(until)
                )
            }
    }

    fun parseItem(icon: String): ItemStack {
        val stack = runCatching { GuiInvButtonEditor.getStack(icon.uppercase()) }.getOrNull()
        if (stack == null || stack.isEmpty) return ItemStack(Items.PAPER)
        return stack
    }
}
