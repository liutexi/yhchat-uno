#!/usr/bin/env python3
"""移除 AGP 9 在 R8 构建中插入的全零 ZIP 对齐占位条目，重新 zipalign 并签名。

背景：AGP 9.4.1 在开启 R8 时会为每个条目写入约 64KB 的空文件名 ZIP 占位记录
（local header 的 extra 字段全零），单个 debug APK 可因此膨胀约 20MB。
这些占位不是正常运行所需，标准 zipalign 4 字节对齐（so 按页对齐）即可满足安装要求。
"""

import os
import shutil
import subprocess
import sys
import zipfile

SDK_ROOT = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or "/opt/android-sdk"


def build_tools_dir() -> str:
    base = os.path.join(SDK_ROOT, "build-tools")
    versions = sorted(os.listdir(base), reverse=True) if os.path.isdir(base) else []
    for v in versions:
        if os.path.isfile(os.path.join(base, v, "apksigner")):
            return os.path.join(base, v)
    raise RuntimeError("未找到 apksigner / zipalign")


def is_padding(info: zipfile.ZipInfo) -> bool:
    return info.filename == "" and info.file_size == 0 and info.compress_size == 0 and len(info.extra) > 1000


def is_old_signature(name: str) -> bool:
    upper = name.upper()
    return upper.startswith("META-INF/") and (
        upper.endswith(".SF") or upper.endswith(".RSA") or upper.endswith(".DSA")
        or upper.endswith(".EC") or upper.endswith("MANIFEST.MF")
    )


def main() -> int:
    if len(sys.argv) < 2:
        print("usage: strip_apk_padding.py <apk> [keystore] [store_pass] [alias] [key_pass]")
        return 1
    apk = os.path.abspath(sys.argv[1])
    keystore = sys.argv[2] if len(sys.argv) > 2 else os.path.expanduser("~/.android/debug.keystore")
    store_pass = sys.argv[3] if len(sys.argv) > 3 else "android"
    key_alias = sys.argv[4] if len(sys.argv) > 4 else "androiddebugkey"
    key_pass = sys.argv[5] if len(sys.argv) > 5 else "android"

    tools = build_tools_dir()
    unaligned = apk + ".stripped"
    aligned = apk + ".aligned"
    removed = 0
    kept = 0
    original_mb = os.path.getsize(apk) / 1048576

    with zipfile.ZipFile(apk, "r") as src, zipfile.ZipFile(unaligned, "w") as dst:
        for info in src.infolist():
            if is_padding(info):
                removed += 1
                continue
            if is_old_signature(info.filename):
                removed += 1
                continue
            zi = zipfile.ZipInfo(info.filename, date_time=info.date_time)
            zi.compress_type = info.compress_type
            zi.external_attr = info.external_attr
            zi.create_system = info.create_system
            zi.comment = info.comment
            dst.writestr(zi, src.read(info))
            kept += 1

    try:
        subprocess.run(
            [os.path.join(tools, "zipalign"), "-p", "-f", "4", unaligned, aligned],
            check=True,
        )
        subprocess.run(
            [
                os.path.join(tools, "apksigner"), "sign",
                "--ks", keystore,
                "--ks-pass", f"pass:{store_pass}",
                "--key-pass", f"pass:{key_pass}",
                "--ks-key-alias", key_alias,
                "--v1-signing-enabled", "true",
                "--v2-signing-enabled", "true",
                "--v3-signing-enabled", "true",
                "--out", apk + ".signed",
                aligned,
            ],
            check=True,
        )
        subprocess.run([os.path.join(tools, "apksigner"), "verify", "--verbose", apk + ".signed"], check=True)
        shutil.move(apk + ".signed", apk)
    finally:
        for tmp in (unaligned, aligned, apk + ".signed"):
            if os.path.exists(tmp):
                os.remove(tmp)

    final_mb = os.path.getsize(apk) / 1048576
    print(f"APK 去填充完成：{original_mb:.2f} MB -> {final_mb:.2f} MB，移除 {removed} 条占位，保留 {kept} 个条目")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
