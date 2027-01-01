package com.alessio.forza.data.repo

import okio.IOException
import retrofit2.HttpException

// What can go wrong with the server, in terms the screens can explain
enum class AppError {
    NETWORK, SERVER, WRONG_LOGIN, WRONG_PASSWORD, EMAIL_TAKEN, INVALID, TOO_MANY, SIGNED_OUT, UNSENT, OTHER_ACCOUNT
}

class AppException(val error: AppError) : Exception(error.name)

fun Throwable.toAppError(): AppError = when (this) {
    is AppException -> error
    is IOException -> AppError.NETWORK
    is HttpException -> when (code()) {
        // on the login a 401 is a wrong password, everywhere else a session that ended
        401 -> if (response()?.raw()?.request?.url?.encodedPath?.endsWith("/auth/login") == true) AppError.WRONG_LOGIN
            else AppError.SIGNED_OUT
        403 -> AppError.WRONG_PASSWORD
        409 -> AppError.EMAIL_TAKEN
        422 -> AppError.INVALID
        429 -> AppError.TOO_MANY
        else -> AppError.SERVER
    }
    else -> AppError.SERVER
}