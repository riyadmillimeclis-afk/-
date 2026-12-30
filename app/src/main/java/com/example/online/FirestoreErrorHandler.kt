package com.example.online

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String,
    tag: String = "OnlineFirestore",
) {
    val user = runCatching { Firebase.auth.currentUser }.getOrNull()
    val payload = JSONObject().apply {
        put("error", exception.message ?: exception.javaClass.simpleName)
        put("operationType", operationType.value)
        put("path", path)
        put(
            "authInfo",
            JSONObject().apply {
                put("userId", user?.uid ?: JSONObject.NULL)
                put("isAnonymous", user?.isAnonymous ?: false)
                val providers = JSONArray()
                user?.providerData?.forEach { info ->
                    providers.put(
                        JSONObject().apply {
                            put("providerId", info.providerId)
                        },
                    )
                }
                put("providerInfo", providers)
            },
        )
    }
    Log.e(tag, "FirestoreError: $payload", exception)
}
