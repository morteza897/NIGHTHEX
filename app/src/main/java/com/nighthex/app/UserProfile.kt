
package com.nighthex.app

data class UserProfile(
    val id: String,
    val username: String? = null,
    val displayName: String = "",
    val avatarUrl: String? = null,
    val bio: String = "",
    val language: String = "fa"
)
