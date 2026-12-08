package website.sessions.core.graphql

import kotlinx.serialization.Serializable
import website.sessions.core.design.SessionsAccountPerson

/*
 * The signed-in person for the account card (`SessionsAccountCard`), for an
 * app whose session doesn't already carry them (Polls, Business). Person
 * avatars always show the photo.
 */

private const val ACCOUNT_PERSON_NAME = "SessionsAccountPerson"
private val ACCOUNT_PERSON = """
    query SessionsAccountPerson {
      me { user { id name { full } email avatar { url(width: 168) } } }
    }
""".trimIndent()

@Serializable private data class AccountPersonData(val me: Me? = null) {
    @Serializable data class Me(val user: User? = null)

    @Serializable data class User(val name: Name? = null, val email: String? = null, val avatar: Avatar? = null)

    @Serializable data class Name(val full: String? = null)

    @Serializable data class Avatar(val url: String? = null)
}

/**
 * The viewer as the account card shows them, or null when no one is signed in.
 * [origin] (`https://host`) resolves a host-relative photo URL.
 */
suspend fun GraphQlClient.accountPerson(origin: String): SessionsAccountPerson? {
    val data: AccountPersonData = execute(ACCOUNT_PERSON_NAME, ACCOUNT_PERSON, EmptyVariables())
    val user = data.me?.user ?: return null
    val photo = user.avatar?.url?.let { if (it.startsWith("/")) origin.trimEnd('/') + it else it }
    return SessionsAccountPerson(name = user.name?.full, email = user.email, photoUrl = photo)
}
