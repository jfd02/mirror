package androidx.fragment.app

import android.os.Bundle
import androidx.activity.ComponentActivity

open class FragmentActivity : ComponentActivity {
    private val contentLayoutId: Int

    constructor() { contentLayoutId = 0 }
    constructor(contentLayoutId: Int) { this.contentLayoutId = contentLayoutId }

    val supportFragmentManager = FragmentManager()
    fun getSupportFragmentManager(): FragmentManager = supportFragmentManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (contentLayoutId != 0) setContentView(contentLayoutId)
    }
}
