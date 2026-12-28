use tauri::WebviewUrl;

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    // Built at compile time from adblock/selectors.json and adblock/inject.js.
    let script = adblock_core::init_script();

    tauri::Builder::default()
        .setup(move |app| {
            // The window loads m.youtube.com directly. Tauri injects `script`
            // at document start on every top-level navigation, including
            // full page loads and hard reloads.
            let url: tauri::Url = "https://m.youtube.com/".parse().expect("valid YouTube URL");
            tauri::WebviewWindowBuilder::new(app, "main", WebviewUrl::External(url))
                .title("YouTube")
                .initialization_script(script)
                .build()?;
            Ok(())
        })
        .run(tauri::generate_context!())
        .expect("error while running YT Adblock");
}

/// JNI bridge used by `AdBlockWebViewClient.kt`.
///
/// The Kotlin class `com.freebuff.ytadblock.AdBlockNative` declares
/// `external fun shouldBlock(url: String, sourceUrl: String): Boolean`.
/// The symbol name below must match that package, class and method.
#[cfg(target_os = "android")]
mod android_jni {
    use jni::objects::{JObject, JString};
    use jni::sys::jboolean;
    use jni::JNIEnv;

    #[no_mangle]
    pub extern "system" fn Java_com_freebuff_ytadblock_AdBlockNative_shouldBlock(
        mut env: JNIEnv,
        _this: JObject,
        url: JString,
        source_url: JString,
    ) -> jboolean {
        let url: String = match env.get_string(&url) {
            Ok(value) => value.into(),
            Err(_) => return 0,
        };
        let source_url: String = match env.get_string(&source_url) {
            Ok(value) => value.into(),
            Err(_) => return 0,
        };
        if adblock_core::should_block(&url, &source_url) {
            1
        } else {
            0
        }
    }
}
