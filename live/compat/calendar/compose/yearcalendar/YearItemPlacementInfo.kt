/*
 * The MIT License (MIT)
 *
 * Copyright (c) 2019 Kizito Nwose
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
// From Kizitonwose Calendar 2.10.0, Android Compose.
package com.kizitonwose.calendar.compose.yearcalendar

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.round
import com.kizitonwose.calendar.core.CalendarMonth
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive

@Immutable
internal data class YearItemCoordinates(
    val firstMonth: CalendarMonth,
    val itemRootCoordinates: LayoutCoordinates,
    val firstMonthCoordinates: LayoutCoordinates,
    val firstDayCoordinates: LayoutCoordinates,
)

@Stable
internal class YearItemPlacementInfo {
    private var itemCoordinates: YearItemCoordinates? = null

    internal var isMonthVisible: ((month: CalendarMonth) -> Boolean)? = null
    internal var monthVerticalSpacingPx = 0
    internal var monthHorizontalSpacingPx = 0
    internal var monthColumns = 0
    internal var contentHeightMode = YearContentHeightMode.Wrap

    fun onItemPlaced(itemCoordinates: YearItemCoordinates) {
        this.itemCoordinates = itemCoordinates
    }

    suspend fun awaitFistMonthDayOffsetAndSize(orientation: Orientation): OffsetSize? {
        var itemCoordinates = this.itemCoordinates
        while (currentCoroutineContext().isActive && itemCoordinates == null) {
            withFrameNanos {}
            itemCoordinates = this.itemCoordinates
        }
        if (itemCoordinates == null) {
            return null
        }
        val (firstMonth, itemRootCoordinates, firstMonthCoordinates, firstDayCoordinates) = itemCoordinates
        val daySize = firstDayCoordinates.size
        val monthOffset = itemRootCoordinates.localPositionOf(firstMonthCoordinates).round()
        val dayOffsetInMonth = firstMonthCoordinates.localPositionOf(firstDayCoordinates).round()
        val monthSize = firstMonthCoordinates.size
        return when (orientation) {
            Orientation.Vertical -> OffsetSize(
                monthOffsetInContainer = monthOffset.y,
                monthSize = monthSize.height,
                monthSpacing = monthVerticalSpacingPx,
                dayOffsetInMonth = dayOffsetInMonth.y,
                daySize = daySize.height,
                dayBodyCount = firstMonth.weekDays.size,
            )

            Orientation.Horizontal -> {
                OffsetSize(
                    monthOffsetInContainer = monthOffset.x,
                    monthSize = monthSize.width,
                    monthSpacing = monthHorizontalSpacingPx,
                    dayOffsetInMonth = dayOffsetInMonth.x,
                    daySize = daySize.width,
                    dayBodyCount = firstMonth.weekDays.first().size,
                )
            }
        }
    }

    @Immutable
    internal data class OffsetSize(
        val monthSize: Int,
        val monthOffsetInContainer: Int,
        val monthSpacing: Int,
        val dayOffsetInMonth: Int,
        val daySize: Int,
        val dayBodyCount: Int,
    )
}
