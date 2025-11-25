package com.android.gmscontrol;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;
import android.widget.Toast;

import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GMSQuickTileService extends TileService {
    private static final String TAG = "GMSQuickTile";
    private static final String PREFS_NAME = "gms_control_prefs";
    private static final String KEY_GMS_ENABLED = "gms_enabled";
    
    private static final String[] GMS_PACKAGES = {
        "com.google.android.gms",
        "com.google.android.gsf",
        "com.android.vending",
        "com.google.android.gsf.login",
        "com.google.android.backuptransport",
        "com.google.android.syncadapters.calendar",
        "com.google.android.syncadapters.contacts"
    };

    private ExecutorService mExecutor = Executors.newSingleThreadExecutor();
    private Handler mHandler = new Handler(Looper.getMainLooper());

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        
        // 获取当前状态
        boolean currentlyEnabled = isGMSEnabled();
        
        // 显示处理中状态
        Tile tile = getQsTile();
        if (tile != null) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.updateTile();
        }
        
        // 异步切换GMS状态
        mExecutor.execute(() -> {
            boolean success = toggleGMS(!currentlyEnabled);
            
            mHandler.post(() -> {
                if (success) {
                    updateTileState();
                    showToast(currentlyEnabled ? 
                        getString(R.string.gms_disabled_toast) : 
                        getString(R.string.gms_enabled_toast));
                } else {
                    updateTileState();
                    showToast(getString(R.string.gms_toggle_failed));
                }
            });
        });
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;

        boolean enabled = isGMSEnabled();
        
        // 设置状态
        tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        
        // 设置标签
        tile.setLabel(getString(R.string.gms_quick_tile_label));
        
        // 设置副标题（可选）
        tile.setSubtitle(enabled ? 
            getString(R.string.gms_status_enabled) : 
            getString(R.string.gms_status_disabled));
        
        // 更新磁贴
        tile.updateTile();
    }

    private boolean isGMSEnabled() {
        try {
            // 从SharedPreferences检查设置
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            return prefs.getBoolean(KEY_GMS_ENABLED, true);
        } catch (Exception e) {
            Log.e(TAG, "Check GMS enabled failed", e);
            return true; // 默认返回启用
        }
    }

    private boolean toggleGMS(boolean enable) {
        // 检查Root权限
        if (!RootUtils.isRootAvailable()) {
            return false;
        }

        boolean success = true;
        
        try {
            // 处理GMS核心包
            for (String pkg : GMS_PACKAGES) {
                try {
                    if (!RootUtils.setAppEnabled(pkg, enable)) {
                        success = false;
                    }
                    Thread.sleep(100);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to toggle " + pkg, e);
                    success = false;
                }
            }

            // 处理自定义应用列表
            Set<String> customApps = AppManagerActivity.getCustomApps(this);
            for (String pkg : customApps) {
                try {
                    RootUtils.setAppEnabled(pkg, enable);
                    Thread.sleep(100);
                } catch (Exception e) {
                    Log.e(TAG, "Failed to toggle custom app " + pkg, e);
                    // 自定义应用失败不影响整体结果
                }
            }

            // 保存设置到SharedPreferences
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
            prefs.edit().putBoolean(KEY_GMS_ENABLED, enable).apply();
            
        } catch (Exception e) {
            Log.e(TAG, "Toggle GMS failed", e);
            success = false;
        }

        return success;
    }

    private void showToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mExecutor != null) {
            mExecutor.shutdown();
        }
    }
}
