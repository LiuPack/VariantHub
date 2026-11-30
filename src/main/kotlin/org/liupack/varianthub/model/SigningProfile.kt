package org.liupack.varianthub.model

/**
 * SigningProfile
 * @author liuxin5690@ystpay.cn
 * @since 2026/11/30
 */
data class SigningProfile(
    val id: String,
    val name: String,
    val storeFile: String,
    val storeType: String,
    val v1: Boolean,
    val v2: Boolean,
    val rememberPassword: Boolean,
)
