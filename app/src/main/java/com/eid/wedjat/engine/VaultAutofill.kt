package com.eid.wedjat.engine

import android.util.SparseArray
import org.mozilla.geckoview.Autofill
import org.mozilla.geckoview.GeckoSession

/**
 * Connects GeckoView's own autofill API to the local vault.
 *
 * GeckoView reports the focused form field with its hint (username, password,
 * email) and hands back the node ids the browser itself uses to fill a field, so
 * filling is `Autofill.Session.autofill(values)` — no JavaScript is injected into
 * the page and the page cannot tell the difference from a person typing.
 *
 * `onSessionCommit` is the browser's own signal that a form was submitted, which
 * is where "save this login?" comes from.
 */
class VaultAutofill(private val vault: PasswordVault) {

    /** Set by whoever owns the screen: called when the page offers a fill or a save. */
    var onOffer: ((Offer) -> Unit)? = null

    var onSaved: ((String) -> Unit)? = null

    /** Something the person can do right now on the focused page. */
    sealed interface Offer {
        data class Fill(val host: String, val entries: List<VaultEntry>) : Offer
        data class Save(val host: String, val username: String, val password: String) : Offer
    }

    private data class Pending(
        val session: GeckoSession,
        val host: String,
        val username: String,
        val password: String,
    )

    private val pending = mutableMapOf<String, Pending>()

    fun attach(tabId: String, session: GeckoSession) {
        session.autofillDelegate = object : Autofill.Delegate {
            override fun onNodeFocus(session: GeckoSession, node: Autofill.Node, data: Autofill.NodeData) {
                if (!isLoginField(node)) return
                val host = PrivacySettings.normalizeHost(node.domain) ?: return
                val matches = vault.forHost(host)
                if (matches.isNotEmpty()) onOffer?.invoke(Offer.Fill(host, matches))
            }

            override fun onSessionCommit(
                session: GeckoSession,
                node: Autofill.Node,
                data: Autofill.NodeData,
            ) {
                val auto = session.autofillSession ?: return
                var username = ""
                var password = ""
                var host: String? = null
                walk(auto.root) { current ->
                    val hint = current.hint
                    val value = auto.dataFor(current)?.value.orEmpty()
                    when (hint) {
                        Autofill.Hint.PASSWORD -> password = value
                        Autofill.Hint.USERNAME, Autofill.Hint.EMAIL_ADDRESS -> username = value
                    }
                    if (host == null) host = PrivacySettings.normalizeHost(current.domain)
                }
                if (password.isBlank()) return
                val clean = host ?: return
                pending[clean] = Pending(session, clean, username, password)
                onOffer?.invoke(Offer.Save(clean, username, password))
            }

            override fun onSessionCancel(session: GeckoSession) {
                pending.entries.removeAll { it.value.session === session }
            }
        }
    }

    /** Fills the entry's username and password into the form that is open now. */
    fun fill(tabSession: GeckoSession?, entry: VaultEntry) {
        val session = tabSession ?: return
        val auto = session.autofillSession ?: return
        val values = SparseArray<CharSequence>()
        walk(auto.root) { node ->
            val id = auto.dataFor(node)?.id ?: return@walk
            when (node.hint) {
                Autofill.Hint.PASSWORD -> values.put(id, entry.password)
                Autofill.Hint.USERNAME, Autofill.Hint.EMAIL_ADDRESS -> values.put(id, entry.username)
            }
        }
        if (values.size() > 0) {
            runCatching { auto.autofill(values) }
        }
    }

    /** Called when the person accepts "save this login". */
    suspend fun save(host: String, username: String, password: String) {
        val existing = vault.forHost(host).firstOrNull { it.username.equals(username, true) }
        if (existing != null) {
            vault.update(existing.copy(password = password, updatedAt = System.currentTimeMillis()))
            onSaved?.invoke("الباسورد اتحدّث في الخزنة")
        } else {
            vault.add(
                VaultEntry(
                    id = "",
                    title = host,
                    username = username,
                    password = password,
                    url = "https://$host",
                ),
            )
            onSaved?.invoke("الباسورد اتحفظ في الخزنة")
        }
    }

    private fun isLoginField(node: Autofill.Node): Boolean = when (node.hint) {
        Autofill.Hint.PASSWORD, Autofill.Hint.USERNAME, Autofill.Hint.EMAIL_ADDRESS -> true
        else -> false
    }

    private fun walk(node: Autofill.Node?, block: (Autofill.Node) -> Unit) {
        if (node == null) return
        block(node)
        node.children.forEach { walk(it, block) }
    }
}
