package dev.klyves.pleos.gildongi.input.command

/** Result of a voice request that names a destination and explicitly asks for guidance. */
enum class NavigationStart(val callbackState: String) {
    STARTED("starting"),

    // The Gleo reply deadline passed while the map or location was still getting ready.
    PENDING("pending"),
    NEEDS_PARKED("needs_parked"),
    NEEDS_LOCATION("needs_location"),
    NEEDS_MAP("needs_map"),
    NOT_FOUND("not_found"),
    CONTEXT_CHANGED("context_changed"),
    UNAVAILABLE("unavailable"),
}
