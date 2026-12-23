package com.eid.wedjat.library

import org.junit.Test

class PunyScratchTest {
    @Test
    fun dump() {
        println("SCRATCH raw=" + Typosquat.check("\u0430pple.com"))
        println("SCRATCH puny=" + Typosquat.check("xn--80ak6aa92e.com"))
        println("SCRATCH cyr2=" + Typosquat.check("g\u043E\u043Egle.com"))
    }
}
