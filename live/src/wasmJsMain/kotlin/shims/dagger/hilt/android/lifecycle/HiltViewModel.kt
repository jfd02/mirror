package dagger.hilt.android.lifecycle

import kotlin.reflect.KClass

annotation class HiltViewModel(val assistedFactory: KClass<*> = Nothing::class)
