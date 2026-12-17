#pragma once

namespace androidtext {

#ifdef ANDROIDTEXT_ANDROID_HINTING
extern thread_local bool useAndroidHinting;

// Android fonts have their own SkTypeface and strike-cache entries. Limit the
// FreeType flag change to measurement and drawing of these fonts.
class AndroidHintingScope {
public:
    explicit AndroidHintingScope(bool enabled = true) : previous_(useAndroidHinting) {
        useAndroidHinting = previous_ || enabled;
    }
    ~AndroidHintingScope() { useAndroidHinting = previous_; }
private:
    bool previous_;
};
#else
class AndroidHintingScope {};
#endif

}  // namespace androidtext
