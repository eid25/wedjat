package com.eid.wedjat.library

/**
 * Host matching for saved logins and privacy rules.
 *
 * The match runs one way only: the rule the user saved covers itself and the sites
 * under it. A password saved for `example.com` fills on `login.example.com`; a
 * password saved for `login.example.com` stays on that one host.
 */
object HostMatch {

    fun covers(host: String, rule: String): Boolean =
        host == rule || host.endsWith(".$rule")
}
