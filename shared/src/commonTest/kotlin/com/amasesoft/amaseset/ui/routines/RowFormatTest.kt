package com.amasesoft.amaseset.ui.routines

import com.amasesoft.amaseset.components.WeightFormat
import kotlin.test.Test
import kotlin.test.assertEquals

class RowFormatTest {

    private val italian = WeightFormat(decimalSeparator = ',', unit = "kg", halfKeySpoken = "mezzo chilo")
    private val english = WeightFormat(decimalSeparator = '.', unit = "kg", halfKeySpoken = "half kilo")

    @Test
    fun weightCellHasTheUnitAndTheInAppSeparator() {
        assertEquals("14,5 kg", weightCellText(29, italian))
        assertEquals("14.5 kg", weightCellText(29, english))
        assertEquals("60 kg", weightCellText(120, english))
    }

    @Test
    fun weightCellIsEmptyWithoutAWeight() {
        assertEquals("", weightCellText(null, italian))
    }
}
