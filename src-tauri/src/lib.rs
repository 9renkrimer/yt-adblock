use tauri::WebviewUrl;

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    // Built at compile time from adblock/selectors.json and adblock/inject.js.
    let script = adblock_core::init_script();

    tauri::Builder::default()
        .setup(move |app| {
            // Build the main window from `app.windows[0]` in tauri.conf.json,
            // with the external URL and the injected script. Building from the
            // config is the supported path on Android.
            let config = app
                .config()
                .app
                .windows
                .first()
                .cloned()
                .ok_or_else(|| std::io::Error::new(std::io::ErrorKind::NotFound, "no window config"))?;

            let url: tauri::Url = "https://m.youtube.com/"
                .parse()
                .expect("valid YouTube URL");

            let mut youtube = config.clone();
            youtube.create = false;
            youtube.url = WebviewUrl::External(url);

            let built = tauri::WebviewWindowBuilder::from_config(app.handle(), &youtube)
                .and_then(|builder| builder.initialization_script(script.clone()).build());

            if built.is_ok() {
                return Ok(());
            }

            // Never exit on a window error: show the bundled page instead, so
            // the app stays open and the error is visible.
            let err = built.err().map(|e| e.to_string()).unwrap_or_default();
            eprintln!("YTAdblock: could not open m.youtube.com: {err}");

            let mut fallback = config;
            fallback.create = false;
            fallback.url = WebviewUrl::App("index.html".into());
            tauri::WebviewWindowBuilder::from_config(app.handle(), &fallback)?.build()?;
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
        // A panic must not cross the FFI boundary: that aborts the app.
        let blocked = std::panic::catch_unwind(|| adblock_core::should_block(&url, &source_url));
        match blocked {
            Ok(true) => 1,
            _ => 0,
        }
    }
}
