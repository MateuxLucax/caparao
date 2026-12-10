package dev.mateux.caparao.model

data class SyncError(val kind: Kind, val detail: String? = null) {

    enum class Kind(val retry: Boolean) {
        UNAUTHORIZED(false),
        REJECTED(false),
        REDIRECTED(false),
        SERVER(true),
        NETWORK(true),
        INVALID_URL(false),
        LOCAL_NETWORK_PERMISSION(false),
        OTHER(true),
    }
}

class SetupException(val kind: SyncError.Kind) : Exception(kind.name)
