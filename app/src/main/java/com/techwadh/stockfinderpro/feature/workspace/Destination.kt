package com.techwadh.stockfinderpro.feature.workspace

enum class Destination(val label: String, val subtitle: String) {
    EXPLORE("Explore", "Discover footage"),
    SEARCH("Search", "Open a video URL"),
    STUDIO("Studio", "Build your visual story"),
    LIBRARY("Library", "Organize your media"),
    TRANSFERS("Transfers", "Manage your downloads"),
    SETTINGS("Settings", "Make it yours");

    companion object {
        fun restore(value: String?): Destination = entries.firstOrNull { it.name == value } ?: EXPLORE
    }
}
