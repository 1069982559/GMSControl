package com.android.gmscontrol;

import android.util.Log;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class RootUtils {
    private static final String TAG = "RootUtils";

    /**
     * 检查是否有Root权限
     */
    public static boolean isRootAvailable() {
        Process process = null;
        DataOutputStream os = null;
        try {
            Log.d(TAG, "Checking root availability...");
            process = Runtime.getRuntime().exec("su");
            os = new DataOutputStream(process.getOutputStream());
            os.writeBytes("id\n");
            os.writeBytes("exit\n");
            os.flush();
            
            int exitValue = process.waitFor();
            Log.d(TAG, "Root check exit value: " + exitValue);
            
            boolean hasRoot = (exitValue == 0);
            Log.d(TAG, "Root available: " + hasRoot);
            return hasRoot;
        } catch (Exception e) {
            Log.e(TAG, "Root not available - exception: " + e.getMessage(), e);
            return false;
        } finally {
            try {
                if (os != null) os.close();
                if (process != null) process.destroy();
            } catch (Exception e) {
                Log.e(TAG, "Error closing root check process", e);
            }
        }
    }

    /**
     * 执行单条Root命令
     */
    public static CommandResult executeCommand(String command) {
        List<String> commands = new ArrayList<>();
        commands.add(command);
        return executeCommands(commands);
    }

    /**
     * 执行多条Root命令
     */
    public static CommandResult executeCommands(List<String> commands) {
        Process process = null;
        DataOutputStream os = null;
        BufferedReader successReader = null;
        BufferedReader errorReader = null;

        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        int exitValue = -1;

        try {
            process = Runtime.getRuntime().exec("su");
            os = new DataOutputStream(process.getOutputStream());

            // 写入命令
            for (String command : commands) {
                Log.d(TAG, "Executing: " + command);
                os.writeBytes(command + "\n");
            }
            os.writeBytes("exit\n");
            os.flush();

            // 读取输出
            successReader = new BufferedReader(new InputStreamReader(process.getInputStream()));
            String line;
            while ((line = successReader.readLine()) != null) {
                output.append(line).append("\n");
            }

            // 读取错误
            errorReader = new BufferedReader(new InputStreamReader(process.getErrorStream()));
            while ((line = errorReader.readLine()) != null) {
                error.append(line).append("\n");
            }

            exitValue = process.waitFor();

        } catch (Exception e) {
            Log.e(TAG, "Execute command failed", e);
            error.append(e.getMessage());
        } finally {
            try {
                if (os != null) os.close();
                if (successReader != null) successReader.close();
                if (errorReader != null) errorReader.close();
                if (process != null) process.destroy();
            } catch (Exception e) {
                Log.e(TAG, "Close stream failed", e);
            }
        }

        return new CommandResult(exitValue == 0, output.toString(), error.toString());
    }

    /**
     * 启用/禁用应用
     */
    public static boolean setAppEnabled(String packageName, boolean enabled) {
        String state = enabled ? "enable" : "disable-user";
        String command = "pm " + state + " " + packageName;
        CommandResult result = executeCommand(command);
        
        // 检查是否因为包不存在而失败
        if (!result.success) {
            String error = result.error.toLowerCase();
            // 如果包不存在或已被卸载
            if (error.contains("not found") || 
                error.contains("does not exist") || 
                error.contains("not installed") ||
                error.contains("unknown package")) {
                // 禁用不存在的包视为成功（因为目标已达成）
                // 启用不存在的包视为失败
                boolean treatAsSuccess = !enabled;
                Log.w(TAG, packageName + " not found, treat as " + (treatAsSuccess ? "success" : "failure") + " for " + state);
                return treatAsSuccess;
            }
        }
        
        Log.d(TAG, "Set " + packageName + " " + state + ": " + result.success + 
                   (result.success ? "" : " (error: " + result.error.trim() + ")"));
        return result.success;
    }

    /**
     * 检查应用是否启用
     */
    public static boolean isAppEnabled(String packageName) {
        try {
            String command = "pm list packages -e " + packageName;
            CommandResult result = executeCommand(command);
            return result.success && result.output.contains(packageName);
        } catch (Exception e) {
            Log.e(TAG, "Check app enabled failed: " + packageName, e);
            return false;
        }
    }

    /**
     * 重启设备
     */
    public static boolean reboot() {
        String command = "reboot";
        CommandResult result = executeCommand(command);
        return result.success;
    }

    /**
     * 命令执行结果
     */
    public static class CommandResult {
        public boolean success;
        public String output;
        public String error;

        public CommandResult(boolean success, String output, String error) {
            this.success = success;
            this.output = output;
            this.error = error;
        }

        @Override
        public String toString() {
            return "CommandResult{success=" + success + 
                   ", output='" + output + "'" +
                   ", error='" + error + "'}";
        }
    }
}
