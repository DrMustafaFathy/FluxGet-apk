use std::collections::HashSet;
use std::fs;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::sync::{Arc, RwLock};

use adblock::engine::Engine;
use adblock::lists::{FilterSet, ParseOptions};
use adblock::request::Request;
use adblock::resources::Resource;
use jni::objects::{JClass, JObjectArray, JString};
use jni::sys::{jboolean, jlong, jstring, JNI_FALSE, JNI_TRUE};
use jni::JNIEnv;
use serde::Serialize;

/// Thread-safe handle wrapping an immutable `Arc<Engine>` behind a `RwLock`.
///
/// Network interception threads only hold the read lock long enough to clone the `Arc`,
/// so rebuilding filter lists never blocks page loads.
struct AdBlockHandle {
    engine: RwLock<Arc<Engine>>,
}

#[derive(Serialize)]
#[serde(rename_all = "camelCase")]
struct CosmeticPayload {
    hide_selectors: Vec<String>,
    procedural_actions: Vec<String>,
    exceptions: Vec<String>,
    injected_script: String,
    generic_hide: bool,
}

fn empty_jstring(env: &JNIEnv) -> jstring {
    env.new_string("")
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn jstr_to_string(env: &mut JNIEnv, input: JString) -> Option<String> {
    if input.is_null() {
        return None;
    }
    env.get_string(&input).ok().map(|s| s.into())
}

fn string_to_jstring(env: &JNIEnv, value: &str) -> jstring {
    env.new_string(value)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn load_resources_from_path(path: &str) -> Vec<Resource> {
    if path.is_empty() {
        return Vec::new();
    }
    let Ok(raw) = fs::read_to_string(path) else {
        return Vec::new();
    };
    serde_json::from_str::<Vec<Resource>>(&raw).unwrap_or_default()
}

fn build_engine_from_files(
    list_paths: &[String],
    resources_path: &str,
    cache_out_path: &str,
) -> Engine {
    let mut filter_set = FilterSet::new(false);

    for path in list_paths {
        if path.is_empty() {
            continue;
        }
        if let Ok(text) = fs::read_to_string(path) {
            filter_set.add_filter_list(text, ParseOptions::default());
        }
    }

    let mut engine = Engine::new_with_filter_set(filter_set);

    let resources = load_resources_from_path(resources_path);
    if !resources.is_empty() {
        engine.use_resources(resources);
    }

    if !cache_out_path.is_empty() {
        let bytes = engine.serialize();
        if !bytes.is_empty() {
            let tmp_path = format!("{cache_out_path}.tmp");
            if fs::write(&tmp_path, &bytes).is_ok() {
                let _ = fs::rename(&tmp_path, cache_out_path);
            }
        }
    }

    engine
}

fn read_string_array(env: &mut JNIEnv, array: JObjectArray) -> Vec<String> {
    if array.is_null() {
        return Vec::new();
    }
    let len = env.get_array_length(&array).unwrap_or(0);
    let mut out = Vec::with_capacity(len.max(0) as usize);
    for i in 0..len {
        if let Ok(obj) = env.get_object_array_element(&array, i) {
            let jstr = JString::from(obj);
            if let Some(s) = jstr_to_string(env, jstr) {
                if !s.is_empty() {
                    out.push(s);
                }
            }
        }
    }
    out
}

fn with_engine<R, F: FnOnce(&Engine) -> R>(handle: jlong, f: F) -> Option<R> {
    if handle == 0 {
        return None;
    }
    let wrapper = unsafe { &*(handle as *const AdBlockHandle) };
    let snapshot = wrapper.engine.read().ok().map(|guard| Arc::clone(&guard))?;
    Some(f(&snapshot))
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_fluxget_manager_browser_adblock_AdBlockNative_nativeCreateEmpty(
    _env: JNIEnv,
    _class: JClass,
) -> jlong {
    let result = catch_unwind(|| {
        let handle = Box::new(AdBlockHandle {
            engine: RwLock::new(Arc::new(Engine::default())),
        });
        Box::into_raw(handle) as jlong
    });
    result.unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_fluxget_manager_browser_adblock_AdBlockNative_nativeLoadSerialized(
    mut env: JNIEnv,
    _class: JClass,
    serialized_path: JString,
    resources_path: JString,
) -> jlong {
    let path = jstr_to_string(&mut env, serialized_path).unwrap_or_default();
    let res_path = jstr_to_string(&mut env, resources_path).unwrap_or_default();

    let result = catch_unwind(|| {
        let bytes = fs::read(&path).ok()?;
        let mut engine = Engine::default();
        engine.deserialize(&bytes).ok()?;
        let resources = load_resources_from_path(&res_path);
        if !resources.is_empty() {
            engine.use_resources(resources);
        }
        let handle = Box::new(AdBlockHandle {
            engine: RwLock::new(Arc::new(engine)),
        });
        Some(Box::into_raw(handle) as jlong)
    });
    result.ok().flatten().unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_fluxget_manager_browser_adblock_AdBlockNative_nativeBuildAndSave(
    mut env: JNIEnv,
    _class: JClass,
    list_paths: JObjectArray,
    resources_path: JString,
    cache_out_path: JString,
) -> jlong {
    let paths = read_string_array(&mut env, list_paths);
    let res_path = jstr_to_string(&mut env, resources_path).unwrap_or_default();
    let out_path = jstr_to_string(&mut env, cache_out_path).unwrap_or_default();

    let result = catch_unwind(AssertUnwindSafe(|| {
        let engine = build_engine_from_files(&paths, &res_path, &out_path);
        let handle = Box::new(AdBlockHandle {
            engine: RwLock::new(Arc::new(engine)),
        });
        Box::into_raw(handle) as jlong
    }));
    result.unwrap_or(0)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_fluxget_manager_browser_adblock_AdBlockNative_nativeReplaceFromFiles(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    list_paths: JObjectArray,
    resources_path: JString,
    cache_out_path: JString,
) -> jboolean {
    if handle == 0 {
        return JNI_FALSE;
    }
    let paths = read_string_array(&mut env, list_paths);
    let res_path = jstr_to_string(&mut env, resources_path).unwrap_or_default();
    let out_path = jstr_to_string(&mut env, cache_out_path).unwrap_or_default();

    let result = catch_unwind(AssertUnwindSafe(|| {
        let new_engine = Arc::new(build_engine_from_files(&paths, &res_path, &out_path));
        let wrapper = unsafe { &*(handle as *const AdBlockHandle) };
        if let Ok(mut guard) = wrapper.engine.write() {
            *guard = new_engine;
            true
        } else {
            false
        }
    }));
    if result.unwrap_or(false) {
        JNI_TRUE
    } else {
        JNI_FALSE
    }
}

/// Fast-path network request check.
///
/// Returns:
/// - `""` if the request is allowed and unmodified
/// - `"B"` if blocked outright
/// - `"R|<data-uri>"` if redirected to a local uBO/Brave surrogate resource
/// - `"W|<url>"` if rewritten (`$removeparam`)
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_fluxget_manager_browser_adblock_AdBlockNative_nativeCheckRequest(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    url: JString,
    source_url: JString,
    request_type: JString,
    method: JString,
) -> jstring {
    let target = match jstr_to_string(&mut env, url) {
        Some(v) if !v.is_empty() => v,
        _ => return empty_jstring(&env),
    };
    let source = jstr_to_string(&mut env, source_url).unwrap_or_default();
    let rtype = jstr_to_string(&mut env, request_type).unwrap_or_else(|| "other".to_string());
    let http_method = jstr_to_string(&mut env, method).unwrap_or_else(|| "GET".to_string());

    let verdict = catch_unwind(AssertUnwindSafe(|| {
        with_engine(handle, |engine| {
            let Ok(req) = Request::new(&target, &source, &rtype, &http_method) else {
                return String::new();
            };
            let res = engine.check_network_request(&req);
            if let Some(redirect) = res.redirect.as_deref() {
                if !redirect.is_empty() {
                    return format!("R|{redirect}");
                }
            }
            if res.should_block() {
                return "B".to_string();
            }
            if let Some(rewritten) = res.rewritten_url.as_deref() {
                if !rewritten.is_empty() && rewritten != target {
                    return format!("W|{rewritten}");
                }
            }
            String::new()
        })
        .unwrap_or_default()
    }))
    .unwrap_or_default();

    string_to_jstring(&env, &verdict)
}

/// Returns JSON matching `quiver_guard_cosmetic.js`:
/// `{ hideSelectors, proceduralActions, exceptions, injectedScript, genericHide }`
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_fluxget_manager_browser_adblock_AdBlockNative_nativeUrlCosmeticResources(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    url: JString,
) -> jstring {
    let target = match jstr_to_string(&mut env, url) {
        Some(v) if !v.is_empty() => v,
        _ => return empty_jstring(&env),
    };

    let json = catch_unwind(AssertUnwindSafe(|| {
        with_engine(handle, |engine| {
            let res = engine.url_cosmetic_resources(&target);
            let payload = CosmeticPayload {
                hide_selectors: res.hide_selectors.into_iter().collect(),
                procedural_actions: res.procedural_actions.into_iter().collect(),
                exceptions: res.exceptions.into_iter().collect(),
                injected_script: res.injected_script,
                generic_hide: res.generichide,
            };
            serde_json::to_string(&payload).unwrap_or_default()
        })
        .unwrap_or_default()
    }))
    .unwrap_or_default();

    string_to_jstring(&env, &json)
}

/// Evaluates generic cosmetic hiding rules for newly discovered DOM classes and IDs.
#[unsafe(no_mangle)]
pub extern "system" fn Java_com_fluxget_manager_browser_adblock_AdBlockNative_nativeHiddenClassIdSelectors(
    mut env: JNIEnv,
    _class: JClass,
    handle: jlong,
    classes_json: JString,
    ids_json: JString,
    exceptions_json: JString,
) -> jstring {
    let classes_raw = jstr_to_string(&mut env, classes_json).unwrap_or_else(|| "[]".to_string());
    let ids_raw = jstr_to_string(&mut env, ids_json).unwrap_or_else(|| "[]".to_string());
    let exceptions_raw =
        jstr_to_string(&mut env, exceptions_json).unwrap_or_else(|| "[]".to_string());

    let json = catch_unwind(AssertUnwindSafe(|| {
        let classes: Vec<String> = serde_json::from_str(&classes_raw).unwrap_or_default();
        let ids: Vec<String> = serde_json::from_str(&ids_raw).unwrap_or_default();
        let exceptions: HashSet<String> =
            serde_json::from_str(&exceptions_raw).unwrap_or_default();

        with_engine(handle, |engine| {
            let selectors = engine.hidden_class_id_selectors(classes, ids, &exceptions);
            serde_json::to_string(&selectors).unwrap_or_else(|_| "[]".to_string())
        })
        .unwrap_or_else(|| "[]".to_string())
    }))
    .unwrap_or_else(|_| "[]".to_string());

    string_to_jstring(&env, &json)
}

#[unsafe(no_mangle)]
pub extern "system" fn Java_com_fluxget_manager_browser_adblock_AdBlockNative_nativeDestroy(
    _env: JNIEnv,
    _class: JClass,
    handle: jlong,
) {
    if handle != 0 {
        let _ = catch_unwind(AssertUnwindSafe(|| unsafe {
            drop(Box::from_raw(handle as *mut AdBlockHandle));
        }));
    }
}
