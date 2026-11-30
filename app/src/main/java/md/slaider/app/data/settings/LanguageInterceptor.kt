package md.slaider.app.data.settings

import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

class LanguageInterceptor @Inject constructor(
    private val languageStore: LanguageStore,
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val language = runBlocking { languageStore.languageFlow.first() }
        val request = chain.request().newBuilder()
            .addHeader("Accept-Language", language.code)
            .build()
        return chain.proceed(request)
    }
}
