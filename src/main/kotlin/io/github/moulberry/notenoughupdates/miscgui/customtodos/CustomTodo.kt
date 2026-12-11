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

package io.github.moulberry.notenoughupdates.miscgui.customtodos

import com.google.gson.annotations.Expose
import io.github.moulberry.notenoughupdates.util.SBInfo

/** Voir l'original ; TemplateUtil et les ecrans CustomTodo* seront portes avec le module « todos ». */
data class CustomTodo(
    @Expose var label: String,
    @Expose var timer: Int,
    @Expose var trigger: String,
    @Expose var icon: String,
    @Expose var isResetOffset: Boolean,
    @Expose var showWhen: Int = 0,
    @Expose var showOnlyWhenReady: Boolean = false,
    @Expose var triggerTarget: TriggerTarget = TriggerTarget.CHAT,
    @Expose var triggerMatcher: TriggerMatcher = TriggerMatcher.CONTAINS,
    @Expose var readyAt: MutableMap<String, Long> = mutableMapOf(),
    @Expose var enabled: MutableMap<String, Boolean> = mutableMapOf(),
) {
    enum class TriggerMatcher {
        REGEX, STARTS_WITH, CONTAINS, EQUALS
    }

    enum class TriggerTarget {
        CHAT, ACTIONBAR, TAB_LIST, SIDEBAR
    }

    fun isValid(): Boolean {
        return timer >= 0 && !trigger.isBlank()
    }

    fun setDoneNow() {
        val t = System.currentTimeMillis()
        readyAt[SBInfo.getInstance().currentProfile ?: return] =
            if (isResetOffset) {
                t + DAY - t % DAY + timer * 1000L
            } else {
                t + timer * 1000L
            }
    }

    var readyAtOnCurrentProfile: Long?
        get() {
            return readyAt[SBInfo.getInstance().currentProfile ?: return null]
        }
        set(value) {
            readyAt[SBInfo.getInstance().currentProfile ?: return] = value ?: return
        }

    var isEnabledOnCurrentProfile: Boolean
        get() {
            return enabled[SBInfo.getInstance().currentProfile ?: return true] ?: true
        }
        set(value) {
            enabled[SBInfo.getInstance().currentProfile ?: return] = value
        }

    companion object {
        const val DAY = 24 * 60 * 60 * 1000L
        const val templatePrefix = "NEU:CUSTOMTODO/"
        fun fromTemplate(data: String): CustomTodo? {
            return io.github.moulberry.notenoughupdates.util.TemplateUtil.maybeDecodeTemplate(templatePrefix, data, CustomTodo::class.java)
                ?.also {
                    it.enabled.clear()
                    it.readyAt.clear()
                }
        }
    }

    fun toTemplate(): String {
        return io.github.moulberry.notenoughupdates.util.TemplateUtil.encodeTemplate(
            templatePrefix,
            this.copy(enabled = mutableMapOf(), readyAt = mutableMapOf())
        )
    }
}
