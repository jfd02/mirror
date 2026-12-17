package dagger.hilt.android

import kotlin.reflect.KClass

annotation class AndroidEntryPoint(val value: KClass<*> = Nothing::class)
annotation class HiltAndroidApp(val value: KClass<*> = Nothing::class)
