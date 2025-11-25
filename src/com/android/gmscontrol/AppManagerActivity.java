package com.android.gmscontrol;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.AsyncTask;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class AppManagerActivity extends Activity {
    private static final String PREFS_NAME = "gms_control_prefs";
    private static final String KEY_CUSTOM_APPS = "custom_apps";
    
    private ListView mListView;
    private ProgressBar mProgressBar;
    private EditText mSearchBox;
    private AppListAdapter mAdapter;
    private List<AppInfo> mAppList = new ArrayList<>();
    private List<AppInfo> mFilteredList = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_manager);

        mListView = findViewById(R.id.app_list);
        mProgressBar = findViewById(R.id.progress_bar);
        mSearchBox = findViewById(R.id.search_box);

        mAdapter = new AppListAdapter(this, mFilteredList);
        mListView.setAdapter(mAdapter);

        // 搜索功能
        mSearchBox.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterApps(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // 加载应用列表
        new LoadAppsTask().execute();

        // 保存按钮
        findViewById(R.id.save_button).setOnClickListener(v -> {
            saveSelectedApps();
            // 保存后重新排序（已选应用置顶）
            sortAppsBySelection();
            filterApps(mSearchBox.getText().toString());
            Toast.makeText(this, R.string.apps_saved, Toast.LENGTH_SHORT).show();
        });
    }

    private void saveSelectedApps() {
        Set<String> selectedApps = new HashSet<>();
        for (AppInfo app : mAppList) {
            if (app.isSelected) {
                selectedApps.add(app.packageName);
            }
        }

        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putStringSet(KEY_CUSTOM_APPS, selectedApps).apply();
    }

    public static Set<String> getCustomApps(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getStringSet(KEY_CUSTOM_APPS, new HashSet<>());
    }

    /**
     * 搜索过滤应用
     */
    private void filterApps(String query) {
        mFilteredList.clear();
        
        if (query == null || query.trim().isEmpty()) {
            // 无搜索条件，显示全部
            mFilteredList.addAll(mAppList);
        } else {
            // 按应用名或包名过滤
            String lowerQuery = query.toLowerCase();
            for (AppInfo app : mAppList) {
                if (app.appName.toLowerCase().contains(lowerQuery) ||
                    app.packageName.toLowerCase().contains(lowerQuery)) {
                    mFilteredList.add(app);
                }
            }
        }
        
        mAdapter.notifyDataSetChanged();
    }

    /**
     * 按选择状态排序（已选应用置顶）
     */
    private void sortAppsBySelection() {
        Collections.sort(mAppList, (a, b) -> {
            // 已选的排在前面
            if (a.isSelected && !b.isSelected) {
                return -1;
            } else if (!a.isSelected && b.isSelected) {
                return 1;
            } else {
                // 相同选择状态，按名称排序
                return a.appName.compareToIgnoreCase(b.appName);
            }
        });
    }

    private class LoadAppsTask extends AsyncTask<Void, Void, List<AppInfo>> {
        @Override
        protected void onPreExecute() {
            mProgressBar.setVisibility(View.VISIBLE);
            mListView.setVisibility(View.GONE);
        }

        @Override
        protected List<AppInfo> doInBackground(Void... params) {
            List<AppInfo> apps = new ArrayList<>();
            PackageManager pm = getPackageManager();
            Set<String> selectedApps = getCustomApps(AppManagerActivity.this);

            List<ApplicationInfo> installedApps = pm.getInstalledApplications(
                PackageManager.GET_META_DATA
            );

            for (ApplicationInfo appInfo : installedApps) {
                // 过滤掉系统应用和本应用
                if ((appInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0 
                    && !appInfo.packageName.equals(getPackageName())) {
                    
                    AppInfo info = new AppInfo();
                    info.packageName = appInfo.packageName;
                    info.appName = appInfo.loadLabel(pm).toString();
                    info.icon = appInfo.loadIcon(pm);
                    info.isSelected = selectedApps.contains(appInfo.packageName);
                    apps.add(info);
                }
            }

            // 按选择状态排序（已选应用置顶），然后按名称排序
            Collections.sort(apps, (a, b) -> {
                if (a.isSelected && !b.isSelected) {
                    return -1;
                } else if (!a.isSelected && b.isSelected) {
                    return 1;
                } else {
                    return a.appName.compareToIgnoreCase(b.appName);
                }
            });

            return apps;
        }

        @Override
        protected void onPostExecute(List<AppInfo> apps) {
            mAppList.clear();
            mAppList.addAll(apps);
            
            // 初始化过滤列表（显示全部）
            mFilteredList.clear();
            mFilteredList.addAll(mAppList);
            
            mAdapter.notifyDataSetChanged();
            
            mProgressBar.setVisibility(View.GONE);
            mListView.setVisibility(View.VISIBLE);
        }
    }

    private static class AppInfo {
        String packageName;
        String appName;
        Drawable icon;
        boolean isSelected;
    }

    private class AppListAdapter extends BaseAdapter {
        private Context mContext;
        private List<AppInfo> mApps;
        private LayoutInflater mInflater;

        AppListAdapter(Context context, List<AppInfo> apps) {
            mContext = context;
            mApps = apps;
            mInflater = LayoutInflater.from(context);
        }

        @Override
        public int getCount() {
            return mApps.size();
        }

        @Override
        public AppInfo getItem(int position) {
            return mApps.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ViewHolder holder;
            if (convertView == null) {
                convertView = mInflater.inflate(R.layout.item_app, parent, false);
                holder = new ViewHolder();
                holder.icon = convertView.findViewById(R.id.app_icon);
                holder.name = convertView.findViewById(R.id.app_name);
                holder.packageName = convertView.findViewById(R.id.package_name);
                holder.checkBox = convertView.findViewById(R.id.checkbox);
                convertView.setTag(holder);
            } else {
                holder = (ViewHolder) convertView.getTag();
            }

            AppInfo app = getItem(position);
            holder.icon.setImageDrawable(app.icon);
            holder.name.setText(app.appName);
            holder.packageName.setText(app.packageName);
            holder.checkBox.setChecked(app.isSelected);

            // 点击整行切换选择状态
            convertView.setOnClickListener(v -> {
                app.isSelected = !app.isSelected;
                holder.checkBox.setChecked(app.isSelected);
            });

            holder.checkBox.setOnClickListener(v -> {
                app.isSelected = holder.checkBox.isChecked();
            });

            return convertView;
        }

        private class ViewHolder {
            ImageView icon;
            TextView name;
            TextView packageName;
            CheckBox checkBox;
        }
    }
}
