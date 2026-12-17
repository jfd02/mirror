package androidx.compose.ui.semantics

private val TestTagsAsResourceId = SemanticsPropertyKey<Boolean>("TestTagsAsResourceId") { parent, _ -> parent }

/** Carries the Android setting on the semantics node. The browser has no Android resource IDs. */
var SemanticsPropertyReceiver.testTagsAsResourceId by TestTagsAsResourceId
