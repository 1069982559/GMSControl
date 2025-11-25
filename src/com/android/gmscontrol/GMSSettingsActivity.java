package com.android.gmscontrol;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.AsyncTask;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.Set;

public class GMSSettingsActivity extends Activity {
    private static final String TAG = "GMSControl";
    private static final String PREFS_NAME = "gms_control_prefs";
    private static final String KEY_GMS_ENABLED = "gms_enabled";
    
    private static final String[] GMS_PACKAGES = {
        "com.google.android.gms",                      // Google Play服务
        "com.google.android.gsf",                      // Google服务框架
        "com.android.vending",                         // Google Play商店
        "com.google.android.gsf.login",                // Google账户管理
        "com.google.android.backuptransport",          // Google备份传输
        "com.google.android.syncadapters.calendar",    // 日历同步
        "com.google.android.syncadapters.contacts"     // 联系人同步
    };

    private Switch mGmsSwitch;
    private TextView mStatusText;
    private TextView mDescriptionText;
    private Button mManageAppsButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        
        try {
            setContentView(R.layout.activity_gms_settings);

            mGmsSwitch = findViewById(R.id.gms_switch);
            mStatusText = findViewById(R.id.status_text);
            mDescriptionText = findViewById(R.id.description_text);
            mManageAppsButton = findViewById(R.id.manage_apps_button);

            // 检查Root权限
            if (!RootUtils.isRootAvailable()) {
                showRootRequiredDialog();
                return;
            }

            // 初始化UI
            initializeUI();
        } catch (Exception e) {
            Log.e(TAG, "onCreate failed", e);
            Toast.makeText(this, "应用初始化失败: " + e.getMessage(), Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void showRootRequiredDialog() {
        new AlertDialog.Builder(this)
            .setTitle("需要Root权限")
            .setMessage("此应用需要Root权限才能正常工作。\n\n" +
                "请确保：\n" +
                "1. 设备已获取Root权限（Magisk/KernelSU）\n" +
                "2. 授予本应用Root权限\n\n" +
                "提示：如果刚才拒绝了授权请求，请点击\"重试\"并在弹窗中选择\"允许\"")
            .setPositiveButton("重试", (dialog, which) -> {
                // 重新检查Root权限
                if (RootUtils.isRootAvailable()) {
                    // 获取到权限，初始化界面
                    initializeUI();
                    Toast.makeText(this, "Root权限已获取", Toast.LENGTH_SHORT).show();
                } else {
                    // 还是没权限，再次显示对话框
                    showRootRequiredDialog();
                }
            })
            .setNegativeButton("退出", (dialog, which) -> finish())
            .setCancelable(false)
            .show();
    }
    
    private void initializeUI() {
        try {
            // 读取当前GMS状态
            updateGMSStatus();

            // 设置开关监听
            mGmsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
                if (buttonView.isPressed()) {
                    showConfirmDialog(isChecked);
                }
            });

            // 管理应用按钮
            mManageAppsButton.setOnClickListener(v -> {
                Intent intent = new Intent(this, AppManagerActivity.class);
                startActivity(intent);
            });
        } catch (Exception e) {
            Log.e(TAG, "Initialize UI failed", e);
            Toast.makeText(this, "界面初始化失败", Toast.LENGTH_SHORT).show();
        }
    }

    private void updateGMSStatus() {
        try {
            // 从SharedPreferences读取状态
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            boolean gmsEnabled = prefs.getBoolean(KEY_GMS_ENABLED, true);

            // 设置开关状态（使用保存的状态）
            mGmsSwitch.setChecked(gmsEnabled);
            
            if (gmsEnabled) {
                mStatusText.setText(R.string.gms_status_enabled);
                mStatusText.setTextColor(getColor(android.R.color.holo_green_dark));
            } else {
                mStatusText.setText(R.string.gms_status_disabled);
                mStatusText.setTextColor(getColor(android.R.color.holo_red_dark));
            }
        } catch (Exception e) {
            Log.e(TAG, "Update GMS status failed", e);
            // 默认显示启用状态
            mGmsSwitch.setChecked(true);
            mStatusText.setText(R.string.gms_status_enabled);
            mStatusText.setTextColor(getColor(android.R.color.holo_green_dark));
        }
    }

    private void showConfirmDialog(boolean enable) {
        String title = enable ? 
            getString(R.string.enable_gms_title) : 
            getString(R.string.disable_gms_title);
        String message = enable ? 
            getString(R.string.enable_gms_message) : 
            getString(R.string.disable_gms_message);

        new AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                toggleGMS(enable);
            })
            .setNegativeButton(android.R.string.cancel, (dialog, which) -> {
                mGmsSwitch.setChecked(!enable);
            })
            .setOnCancelListener(dialog -> {
                mGmsSwitch.setChecked(!enable);
            })
            .show();
    }

    private void toggleGMS(boolean enable) {
        new ToggleGMSTask(enable).execute();
    }

    private class ToggleGMSTask extends AsyncTask<Void, String, Boolean> {
        private boolean mEnable;
        private ProgressDialog mProgressDialog;

        ToggleGMSTask(boolean enable) {
            mEnable = enable;
        }

        @Override
        protected void onPreExecute() {
            mProgressDialog = new ProgressDialog(GMSSettingsActivity.this);
            mProgressDialog.setMessage(mEnable ? 
                getString(R.string.enabling_gms) : 
                getString(R.string.disabling_gms));
            mProgressDialog.setCancelable(false);
            mProgressDialog.show();
        }

        @Override
        protected Boolean doInBackground(Void... params) {
            int successCount = 0;
            int totalCount = GMS_PACKAGES.length;
            
            // 核心包列表（这些包失败会影响成功判断）
            String[] corePackages = {
                "com.google.android.gms",
                "com.google.android.gsf",
                "com.android.vending"
            };
            
            boolean coreSuccess = true;
            
            // 处理GMS核心包
            for (String pkg : GMS_PACKAGES) {
                try {
                    publishProgress(getString(R.string.processing_package, pkg));
                    boolean result = RootUtils.setAppEnabled(pkg, mEnable);
                    
                    if (result) {
                        successCount++;
                    } else {
                        // 检查是否是核心包
                        boolean isCore = false;
                        for (String core : corePackages) {
                            if (pkg.equals(core)) {
                                isCore = true;
                                coreSuccess = false;
                                break;
                            }
                        }
                        Log.w(TAG, "Failed to toggle " + pkg + " (core: " + isCore + ")");
                    }
                    Thread.sleep(200); // 短暂延迟确保设置生效
                } catch (Exception e) {
                    Log.e(TAG, "Exception toggling " + pkg, e);
                }
            }

            // 处理自定义应用列表
            Set<String> customApps = AppManagerActivity.getCustomApps(GMSSettingsActivity.this);
            for (String pkg : customApps) {
                try {
                    publishProgress(getString(R.string.processing_custom_app, pkg));
                    RootUtils.setAppEnabled(pkg, mEnable);
                    Thread.sleep(200);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to toggle custom app " + pkg, e);
                    // 自定义应用失败不影响整体结果
                }
            }

            // 保存设置到SharedPreferences
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            prefs.edit().putBoolean(KEY_GMS_ENABLED, mEnable).apply();

            Log.i(TAG, "Toggle completed: " + successCount + "/" + totalCount + " packages, core success: " + coreSuccess);
            
            // 只要核心包成功就认为操作成功
            // 某些同步适配器包可能不存在或已被禁用，可以忽略
            return coreSuccess;
        }

        @Override
        protected void onProgressUpdate(String... values) {
            if (mProgressDialog != null && values.length > 0) {
                mProgressDialog.setMessage(values[0]);
            }
        }

        @Override
        protected void onPostExecute(Boolean success) {
            if (mProgressDialog != null) {
                mProgressDialog.dismiss();
            }

            if (success) {
                updateGMSStatus();
                Toast.makeText(
                    GMSSettingsActivity.this,
                    mEnable ? "GMS已启用" : "GMS已禁用",
                    Toast.LENGTH_SHORT
                ).show();
            } else {
                Toast.makeText(
                    GMSSettingsActivity.this, 
                    R.string.gms_toggle_failed, 
                    Toast.LENGTH_LONG
                ).show();
                mGmsSwitch.setChecked(!mEnable);
            }
        }
    }

}
