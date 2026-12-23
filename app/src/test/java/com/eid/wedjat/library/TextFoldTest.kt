package com.eid.wedjat.library

import org.junit.Assert.assertEquals
import org.junit.Test

class TextFoldTest {

    @Test
    fun `arabic letter variants fold together`() {
        assertEquals(TextFold.fold("أحمد"), TextFold.fold("احمد"))
        assertEquals(TextFold.fold("إسلام"), TextFold.fold("اسلام"))
        assertEquals(TextFold.fold("مدرسة"), TextFold.fold("مدرسه"))
        assertEquals(TextFold.fold("مصطفى"), TextFold.fold("مصطفي"))
        assertEquals(TextFold.fold("مسؤول"), TextFold.fold("مسوول"))
    }

    @Test
    fun `harakat and tatweel are ignored`() {
        assertEquals(TextFold.fold("مَدْرَسَة"), TextFold.fold("مدرسة"))
        assertEquals(TextFold.fold("مـــدرسة"), TextFold.fold("مدرسة"))
    }

    @Test
    fun `latin case and runs of spaces fold`() {
        assertEquals("hello world", TextFold.fold("  Hello   WORLD  "))
        assertEquals("", TextFold.fold("   "))
    }
}
