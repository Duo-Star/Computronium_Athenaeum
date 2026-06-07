use eframe::egui;

// 定义你的 App 结构体
#[derive(Default)]
pub struct MyApp {
    text: String,
}

impl eframe::App for MyApp {
    fn update(&mut self, ctx: &egui::Context, _frame: &mut eframe::Frame) {
        egui::CentralPanel::default().show(ctx, |ui| {
            ui.heading("Hello Android from Rust!");
            ui.text_edit_singleline(&mut self.text);
        });
    }
}

// ==========================================
// 桌面端入口 (如果在 main.rs 调用可忽略此段)
// ==========================================
#[cfg(not(target_os = "android"))]
pub fn run_native() {
    let native_options = eframe::NativeOptions::default();
    let _ = eframe::run_native(
        "My App",
        native_options,
        Box::new(|_cc| Ok(Box::new(MyApp::default()))), // ⚠️ 注意这里的 Ok(...)
    );
}

// ==========================================
// Android 入口 (关键部分)
// ==========================================
#[cfg(target_os = "android")]
use eframe::android_activity;
#[cfg(target_os = "android")]
use eframe::android_activity::{AndroidApp, InputStatus};

#[cfg(target_os = "android")]
#[no_mangle]
fn android_main(app: AndroidApp) {
    use eframe::NativeOptions;

    // 初始化日志，方便通过 adb logcat 查看
    android_logger::init_once(
        android_logger::Config::default().with_max_level(log::LevelFilter::Info),
    );

    let options = NativeOptions {
        android_app: Some(app), // 必须将 android_app 传入 options
        ..Default::default()
    };

    // 启动 eframe
    let _ = eframe::run_native(
        "My Android App",
        options,
        Box::new(|_cc| Box::new(MyApp::default())),
    );
}
