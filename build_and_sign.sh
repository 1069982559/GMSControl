#!/bin/bash
# GMS Control 应用编译和签名脚本

set -e

APP_NAME="GMSControl"
PACKAGE_NAME="com.android.gmscontrol"
BUILD_DIR="build"
OUT_APK="${BUILD_DIR}/${APP_NAME}.apk"
SIGNED_APK="${BUILD_DIR}/${APP_NAME}_signed.apk"

echo "=== 开始编译 ${APP_NAME} ==="

# 创建构建目录
mkdir -p ${BUILD_DIR}
mkdir -p ${BUILD_DIR}/obj
mkdir -p ${BUILD_DIR}/gen

# 1. 生成R.java
echo "步骤1: 生成资源文件..."
aapt package -f -m \
    -J ${BUILD_DIR}/gen \
    -M AndroidManifest.xml \
    -S res \
    -I $ANDROID_HOME/platforms/android-33/android.jar

# 2. 编译Java源码
echo "步骤2: 编译Java源码..."
javac -d ${BUILD_DIR}/obj \
    -classpath $ANDROID_HOME/platforms/android-33/android.jar \
    -sourcepath src \
    ${BUILD_DIR}/gen/${PACKAGE_NAME//.//}/R.java \
    src/com/android/gmscontrol/*.java

# 3. 转换为DEX
echo "步骤3: 转换为DEX格式..."
dx --dex --output=${BUILD_DIR}/classes.dex ${BUILD_DIR}/obj

# 4. 打包APK
echo "步骤4: 打包APK..."
aapt package -f \
    -M AndroidManifest.xml \
    -S res \
    -I $ANDROID_HOME/platforms/android-33/android.jar \
    -F ${OUT_APK}

# 5. 添加DEX到APK
cd ${BUILD_DIR}
aapt add ${APP_NAME}.apk classes.dex
cd ..

# 6. 使用平台签名
echo "步骤5: 签名APK..."
if [ -f "platform.pk8" ] && [ -f "platform.x509.pem" ]; then
    java -jar signapk.jar platform.x509.pem platform.pk8 ${OUT_APK} ${SIGNED_APK}
    echo "=== 编译完成! ==="
    echo "输出: ${SIGNED_APK}"
else
    echo "警告: 未找到平台签名文件，使用调试签名..."
    jarsigner -verbose -keystore ~/.android/debug.keystore \
        -storepass android -keypass android \
        ${OUT_APK} androiddebugkey
    echo "=== 编译完成! ==="
    echo "输出: ${OUT_APK} (调试签名)"
fi

echo ""
echo "安装命令: adb install -r ${SIGNED_APK}"
