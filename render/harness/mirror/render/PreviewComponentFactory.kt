package mirror.render

import android.app.AppComponentFactory
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.annotation.RealObject
import org.robolectric.shadow.api.Shadow
import org.robolectric.util.ReflectionHelpers.ClassParameter.from

/** Keep opt-in application startup overrides within the preview sandbox. */
@Implements(AppComponentFactory::class, minSdk = 28)
class PreviewComponentFactory {
    @RealObject private lateinit var factory: AppComponentFactory

    private val excludedReceivers = System.getProperty("canvas.excludeReceivers").orEmpty().split(',').toSet()

    @Implementation
    protected fun instantiateApplication(loader: ClassLoader, name: String): Application {
        if (java.lang.Boolean.getBoolean("canvas.useDefaultApplication")) return Application()
        return Shadow.directlyOn(factory, AppComponentFactory::class.java, "instantiateApplication",
            from(ClassLoader::class.java, loader), from(String::class.java, name))
    }

    @Implementation
    protected fun instantiateReceiver(loader: ClassLoader, name: String, intent: Intent?): BroadcastReceiver {
        // Robolectric eagerly instantiates manifest receivers before Application.onCreate.
        if (name in excludedReceivers) return object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = Unit
        }
        return Shadow.directlyOn(factory, AppComponentFactory::class.java, "instantiateReceiver",
            from(ClassLoader::class.java, loader), from(String::class.java, name), from(Intent::class.java, intent))
    }
}
