package com.harid.fieldopslite.feature.task.data.mapper

import com.harid.fieldopslite.feature.task.domain.model.OwnerScope

/** Collision-proof mapping between [OwnerScope] and SQLite `owner_key` strings. */
object OwnerScopeMapper {
    const val DEVICE_LOCAL_KEY = "local:device"
    private const val ACCOUNT_PREFIX = "account:"

    fun toStorageKey(ownerScope: OwnerScope): String = when (ownerScope) {
        OwnerScope.DeviceLocal -> DEVICE_LOCAL_KEY
        is OwnerScope.Account -> {
            val trimmed = ownerScope.accountId.trim()
            require(trimmed.isNotEmpty()) { "Account ID must not be blank" }
            "$ACCOUNT_PREFIX$trimmed"
        }
    }

    fun toDomain(storageKey: String): OwnerScope = when {
        storageKey == DEVICE_LOCAL_KEY -> OwnerScope.DeviceLocal
        storageKey.startsWith(ACCOUNT_PREFIX) -> {
            val accountId = storageKey.removePrefix(ACCOUNT_PREFIX)
            require(accountId.isNotEmpty()) { "Account storage key has empty id" }
            OwnerScope.Account(accountId)
        }
        else -> error("Unknown owner storage key: $storageKey")
    }

    fun toAccountDomain(storageKey: String): OwnerScope.Account {
        val domain = toDomain(storageKey)
        require(domain is OwnerScope.Account) {
            "Expected account owner storage key, found: $storageKey"
        }
        return domain
    }
}
