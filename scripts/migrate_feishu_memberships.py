#!/usr/bin/env python3
"""
飞书「软件购买记录」52 -> 50 条数字会员幂等迁移脚本（V1.2）。

特点：
1. 调用 lark-cli 拉取「永久」(tbl2vTjwUntolmRO) 与「月费」(tbl6B0de0RVib0oQ) 到内存，并在 finally 中删除临时导出文件。
2. 绝不在控制台日志或仓库中打印/留存任何激活码或原始账号明文。
3. 默认 --dry-run 输出脱敏核对报告；仅在授权并设置 DL_MEMBERSHIP_IMPORT_ENABLED=true 后使用 --apply 调用受控接口 POST /api/memberships/import。
"""
import argparse
import getpass
import hashlib
import http.cookiejar
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import urllib.request
from typing import Any, Dict, List, Optional

BASE_TOKEN = "Qzyub4hhQaYsSZs9UbPc4n2NnFc"
PERMANENT_TABLE_ID = "tbl2vTjwUntolmRO"
MONTHLY_TABLE_ID = "tbl6B0de0RVib0oQ"

CATEGORY_CODE_MAP = {
    # 笔记文档 (10)
    "幕布": "note", "印象笔记": "note", "得到大脑(GET笔记)": "note", "腾讯文档": "note",
    "纯纯写作": "note", "一本日记": "note", "日子": "note", "Journal": "note",
    "Femind": "note", "樊登": "note",
    # 视频类 (5)
    "EMBY": "video", "爱奇艺": "video", "腾讯视频": "video", "芒果 TV": "video", "PPTV": "video",
    # 音乐类 (3)
    "音流": "music", "QQ音乐": "music", "网易云音乐": "music",
    # 购物生活 (3)
    "京东Plus": "shopping", "淘宝88VIP": "shopping", "饿了么": "shopping",
    # 网络与服务 (3)
    "Stash": "network", "habridge": "network", "神医助手": "network",
    # 云服务与存储 (1)
    "MTphoto": "cloud",
}

PRESET_ICON_BY_NAME = {
    "Quicker": "preset:membership/quicker",
    "uTools": "preset:membership/utools",
    "pixpin": "preset:membership/pixpin",
    "Snipaste": "preset:membership/pixpin",
    "Listary Pro": "preset:membership/listary",
    "印象笔记": "preset:membership/yinxiang",
    "幕布": "preset:membership/mubu",
    "得到大脑(GET笔记)": "preset:membership/getnote",
    "京东Plus": "preset:membership/jd-plus",
    "淘宝88VIP": "preset:membership/88vip",
    "QQ音乐": "preset:membership/qq-music",
    "网易云音乐": "preset:membership/netease-music",
    "爱奇艺": "preset:membership/iqiyi",
    "腾讯视频": "preset:membership/tencent-video",
    "EMBY": "preset:membership/emby",
    "音流": "preset:membership/emby",
    "MTphoto": "preset:membership/mtphoto",
    "Tasker": "preset:membership/tasker",
    "habridge": "preset:membership/tasker",
    "Stash": "preset:membership/stash",
    "一个木函": "preset:membership/muhan",
    "划词翻译": "preset:membership/hcfy",
    "甲壳虫ADB": "preset:membership/jiakechuang-adb",
    "Sence": "preset:membership/sence",
    "纯纯写作": "preset:membership/purewriter",
    "冰箱": "preset:membership/icebox",
    "存储重定向 (App Ops)": "preset:membership/appops",
    "NFC卡模拟器": "preset:membership/nfc-emulator",
    "Femind": "preset:membership/femind",
    "Thanox Pro": "preset:membership/thanox",
    "轻启动": "preset:membership/qingqidong",
    "Stardock Groupy": "preset:membership/stardock-groupy",
    "Stardock Fences": "preset:membership/stardock-fences",
    "黑域2": "preset:membership/brevent",
    "黑域23": "preset:membership/brevent",
    "Join": "preset:membership/join",
    "一本日记": "preset:membership/yibenriji",
    "日子": "preset:membership/rizi",
    "NotifyBuddy": "preset:membership/notifybuddy",
    "Journal": "preset:membership/journal",
    "流舟文件": "preset:membership/liuzhou-file",
    "爱玩机工具箱": "preset:membership/aiwanji",
    "饿了么": "preset:membership/eleme",
    "芒果 TV": "preset:membership/mgtv",
    "PPTV": "preset:membership/pptv",
    "樊登": "preset:membership/fandeng",
    "腾讯文档": "preset:membership/tencent-docs",
}

MERGED_MONTHLY_TO_PERMANENT_NAME = {"幕布", "印象笔记"}
EXPIRED_UNPRICED_YEARLY = {"京东Plus", "淘宝88VIP", "腾讯文档"}

MD_LINK_RE = re.compile(r"\[[^\]]*\]\((https?://[^)\s]+)\)")


def extract_url(raw: Any) -> Optional[str]:
    if not raw or not isinstance(raw, str):
        return None
    s = raw.strip()
    m = MD_LINK_RE.search(s)
    url = m.group(1) if m else s
    return url if url.startswith(("http://", "https://")) else None


def join_list(val: Any) -> Optional[str]:
    if isinstance(val, list):
        cleaned = [str(x).strip() for x in val if str(x).strip()]
        return ", ".join(cleaned) if cleaned else None
    if isinstance(val, str) and val.strip():
        return val.strip()
    return None


def date_only(val: Any) -> Optional[str]:
    if not val or not isinstance(val, str):
        return None
    s = val.strip()
    return s[:10] if len(s) >= 10 else None


def parse_amount(val: Any) -> Optional[float]:
    if val is None or val == "":
        return None
    try:
        return round(float(val), 2)
    except (ValueError, TypeError):
        return None


def payload_hash(obj: Dict[str, Any]) -> str:
    canonical = json.dumps(obj, ensure_ascii=False, sort_keys=True, separators=(",", ":"))
    return hashlib.sha256(canonical.encode("utf-8")).hexdigest()


def resolve_lark_cli() -> List[str]:
    for name in ("lark-cli", "lark-cli.cmd", "lark-cli.ps1"):
        found = shutil.which(name)
        if found:
            if found.lower().endswith(".ps1"):
                pwsh = shutil.which("pwsh") or shutil.which("powershell") or "pwsh"
                return [pwsh, "-NoProfile", "-File", found]
            return [found]
    return ["lark-cli"]


def fetch_feishu_table(table_id: str) -> List[Dict[str, Any]]:
    with tempfile.TemporaryDirectory(prefix="dl_feishu_") as tmp:
        cmd = [
            *resolve_lark_cli(), "base", "+record-list",
            "--base-token", BASE_TOKEN,
            "--table-id", table_id,
            "--limit", "200",
        ]
        raw = subprocess.check_output(cmd, cwd=tmp, text=True, encoding="utf-8")
        meta = json.loads(raw)
        rec_file = meta.get("record_file")
        if not rec_file:
            raise RuntimeError(f"未找到导出文件：{table_id}")
        rec_path = rec_file if os.path.isabs(rec_file) else os.path.join(tmp, rec_file)
        if not os.path.exists(rec_path):
            raise RuntimeError(f"导出文件不存在：{table_id}")
        rows: List[Dict[str, Any]] = []
        with open(rec_path, encoding="utf-8") as f:
            for line in f:
                if line.strip():
                    rows.append(json.loads(line))
        # TemporaryDirectory 自动删除 rec_file 和 manifest_file
        return rows


def build_import_payload(perm_rows: List[Dict[str, Any]], month_rows: List[Dict[str, Any]],
                         cat_id_by_code: Dict[str, int], plat_id_by_name: Dict[str, int]) -> Dict[str, Any]:
    items: List[Dict[str, Any]] = []
    perm_source_by_name: Dict[str, str] = {}
    summary_stats = {
        "permanent": 0, "recurring": 0, "merged": 0,
        "usd_pending_fx": [], "missing_platforms": set(), "warnings": [],
    }

    perm_scope = f"{BASE_TOKEN}:{PERMANENT_TABLE_ID}"
    month_scope = f"{BASE_TOKEN}:{MONTHLY_TABLE_ID}"

    for r in perm_rows:
        rid = str(r["record_id"])
        name = str(r["名称"]).strip()
        perm_source_by_name[name] = rid
        status_raw = join_list(r.get("使用状态"))
        manual_status = "STOPPED" if status_raw == "停用" else ("LOST" if status_raw == "丢失" else None)
        notes = f"来源：飞书永久表 {rid}"
        if not status_raw:
            notes += "；迁移待确认状态（原表为空）"
            summary_stats["warnings"].append(f"{name}: 原状态为空，暂归 ACTIVE")
        if name in {"黑域2", "黑域23"}:
            notes += "；迁移待核对是否为同一软件"
            summary_stats["warnings"].append(f"{name}: 保留独立记录待人工核对")

        buy_platform = join_list(r.get("购买平台"))
        if buy_platform and buy_platform not in plat_id_by_name:
            summary_stats["missing_platforms"].add(buy_platform)
        amount = parse_amount(r.get("购买价格"))
        currency = "USD" if buy_platform == "Google Play" and amount is not None else "CNY"
        if currency == "USD":
            summary_stats["usd_pending_fx"].append(f"{name} ({amount} USD)")

        purchase_date = date_only(r.get("购买日期"))
        cat_code = CATEGORY_CODE_MAP.get(name, "efficiency")
        membership = {
            "name": name,
            "categoryId": cat_id_by_code.get(cat_code),
            "billingType": "PERMANENT",
            "billingCycle": "NONE",
            "renewalIntent": "NONE",
            "manualStatus": manual_status,
            "usePlatform": join_list(r.get("使用平台")),
            "seatLimit": str(r["账号限制"]).strip() if r.get("账号限制") else None,
            "icon": PRESET_ICON_BY_NAME.get(name),
            "licenseKey": str(r["激活码"]).strip() if r.get("激活码") else None,
            "websiteUrl": extract_url(r.get("软件地址")),
            "externalNoteUrl": extract_url(r.get("印象笔记")),
            "description": str(r["软件介绍"]).strip() if r.get("软件介绍") else None,
            "notes": notes,
            "legacyFirstPurchaseDate": purchase_date,
            "remindEnabled": False,
        }
        initial_record = None
        if amount is not None or purchase_date is not None:
            initial_record = {
                "recordType": "INITIAL",
                "planName": "永久买断",
                "platformId": plat_id_by_name.get(buy_platform) if buy_platform else None,
                "purchaseDate": purchase_date,
                "originalAmount": amount,
                "currency": currency,
                "exchangeRate": None,
                "amountCny": amount if (currency == "CNY" and amount is not None) else None,
                "sourceRecordKey": f"feishu:{BASE_TOKEN}:{PERMANENT_TABLE_ID}:{rid}:initial",
            }
        # 计算脱敏语义哈希（排除敏感激活码明文）
        hash_input = {k: v for k, v in membership.items() if k != "licenseKey"}
        hash_input["hasLicenseKey"] = bool(membership["licenseKey"])
        items.append({
            "sourceRecordId": rid,
            "sourcePayloadHash": payload_hash(hash_input),
            "resolution": "PRIMARY",
            "membership": membership,
            "initialRecord": initial_record,
        })
        summary_stats["permanent"] += 1

    for r in month_rows:
        rid = str(r["record_id"])
        name = str(r["名称"]).strip()
        expire_date = date_only(r.get("到期时间"))
        if name in MERGED_MONTHLY_TO_PERMANENT_NAME and name in perm_source_by_name:
            items.append({
                "sourceRecordId": rid,
                "sourcePayloadHash": payload_hash({"name": name, "longTermUntil": expire_date}),
                "resolution": "MERGED",
                "targetSourceSystem": "FEISHU_BASE",
                "targetSourceScope": perm_scope,
                "targetSourceRecordId": perm_source_by_name[name],
                "mergedLongTermUntil": expire_date,
            })
            summary_stats["merged"] += 1
            continue

        buy_platform = join_list(r.get("购买平台"))
        if buy_platform and buy_platform not in plat_id_by_name:
            summary_stats["missing_platforms"].add(buy_platform)
        amount = parse_amount(r.get("购买价格"))
        cat_code = CATEGORY_CODE_MAP.get(name, "other")

        if name == "得到大脑(GET笔记)":
            cycle = "YEARLY"
            manual_status = None
            intent = "PLANNED"
            remind = True
            notes = f"来源：飞书月费表 {rid}"
        elif name in EXPIRED_UNPRICED_YEARLY:
            cycle = "YEARLY"
            manual_status = None
            intent = "PLANNED"
            remind = False
            notes = f"来源：飞书月费表 {rid}；迁移推断年付，默认静音待确认是否续费/停订"
        else:
            cycle = "MONTHLY"
            manual_status = "STOPPED"
            intent = "STOPPED"
            remind = False
            notes = f"来源：飞书月费表 {rid}；历史停订占位，未核实周期"

        membership = {
            "name": name,
            "categoryId": cat_id_by_code.get(cat_code),
            "billingType": "RECURRING",
            "billingCycle": cycle,
            "renewalIntent": intent,
            "manualStatus": manual_status,
            "icon": PRESET_ICON_BY_NAME.get(name),
            "notes": notes,
            "legacyExpireDate": expire_date,
            "remindEnabled": remind,
        }
        initial_record = None
        if amount is not None:
            initial_record = {
                "recordType": "INITIAL",
                "planName": "历史迁入",
                "platformId": plat_id_by_name.get(buy_platform) if buy_platform else None,
                "purchaseDate": None,
                "periodEnd": expire_date,
                "originalAmount": amount,
                "currency": "CNY",
                "amountCny": amount,
                "sourceRecordKey": f"feishu:{BASE_TOKEN}:{MONTHLY_TABLE_ID}:{rid}:initial",
            }
        items.append({
            "sourceRecordId": rid,
            "sourcePayloadHash": payload_hash(membership),
            "resolution": "PRIMARY",
            "membership": membership,
            "initialRecord": initial_record,
        })
        summary_stats["recurring"] += 1

    return {
        "perm_scope": perm_scope,
        "month_scope": month_scope,
        "items": items,
        "stats": summary_stats,
    }


def main() -> int:
    parser = argparse.ArgumentParser(description="飞书「软件购买记录」数字会员幂等迁移工具")
    parser.add_argument("--api-base", default="http://127.0.0.1:8080/api", help="DigiLedger API 基地址")
    parser.add_argument("--cookie", default=os.environ.get("DL_SESSION_COOKIE", ""), help="登录会话 Cookie")
    parser.add_argument("--csrf", default=os.environ.get("DL_CSRF_TOKEN", ""), help="CSRF Header 值")
    parser.add_argument("--prompt-login", action="store_true", help="在本机交互输入 DigiLedger 登录密码（隐藏回显，不落盘）")
    parser.add_argument("--apply", action="store_true", help="实际执行导入（需后端开启 DL_MEMBERSHIP_IMPORT_ENABLED=true）")
    args = parser.parse_args()

    perm_rows = fetch_feishu_table(PERMANENT_TABLE_ID)
    month_rows = fetch_feishu_table(MONTHLY_TABLE_ID)

    # dry-run 默认使用空 ID 映射输出脱敏报告
    built = build_import_payload(perm_rows, month_rows, {}, {})
    st = built["stats"]
    print(f"拉取完成：永久 {len(perm_rows)} 条 + 月费 {len(month_rows)} 条 = {len(perm_rows) + len(month_rows)} 条来源")
    print(f"目标计划：PERMANENT {st['permanent']} / RECURRING {st['recurring']} / MERGED {st['merged']} -> 共 {st['permanent'] + st['recurring']} 条主档")
    print(f"拟标 USD 待折算 ({len(st['usd_pending_fx'])}): {', '.join(st['usd_pending_fx'])}")
    if st["warnings"]:
        print("异常提示：")
        for w in st["warnings"]:
            print(f"  - {w}")

    if not args.apply:
        print("\n[dry-run] 未写入后端。确认无误并开启 DL_MEMBERSHIP_IMPORT_ENABLED=true 后附加 --apply 执行。")
        return 0

    cookie_jar = http.cookiejar.CookieJar()
    opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(cookie_jar))
    csrf_token = args.csrf or ""
    base = args.api_base.rstrip("/")

    def build_headers() -> Dict[str, str]:
        h = {"Content-Type": "application/json"}
        if args.cookie:
            h["Cookie"] = args.cookie
        if csrf_token:
            h["X-CSRF-Token"] = csrf_token
        return h

    def api_get(path: str) -> Any:
        req = urllib.request.Request(f"{base}{path}", headers=build_headers())
        with opener.open(req, timeout=30) as resp:
            body = json.loads(resp.read().decode("utf-8"))
            if body.get("code") != 200:
                raise RuntimeError(body.get("msg"))
            return body["data"]

    def api_post(path: str, payload: Dict[str, Any]) -> Any:
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8")
        req = urllib.request.Request(f"{base}{path}", data=data, headers=build_headers(), method="POST")
        with opener.open(req, timeout=60) as resp:
            body = json.loads(resp.read().decode("utf-8"))
            if body.get("code") != 200:
                raise RuntimeError(body.get("msg"))
            return body["data"]

    if args.prompt_login:
        status_data = api_get("/auth/status")
        csrf_token = status_data.get("csrfToken") or ""
        if not status_data.get("authenticated"):
            pwd = os.environ.get("DL_AUTH_PASSWORD") or getpass.getpass("DigiLedger 登录密码（输入不回显）: ")
            login_data = api_post("/auth/login", {"password": pwd})
            csrf_token = login_data.get("csrfToken") or csrf_token
            print("登录成功，已获取内存会话。")

    cats = {c["code"]: c["id"] for c in api_get("/membership-categories")}
    plats = {p["name"]: p["id"] for p in api_get("/dict/platforms")}
    built = build_import_payload(perm_rows, month_rows, cats, plats)
    if built["stats"]["missing_platforms"]:
        print("待补建 dict_platform 渠道:", sorted(built["stats"]["missing_platforms"]))

    # 先按永久表 scope 导入全部 PRIMARY，再按月费表 scope 导入（含 MERGED）
    perm_items = [i for i in built["items"] if i["resolution"] == "PRIMARY" and i["membership"]["billingType"] == "PERMANENT"]
    month_items = [i for i in built["items"] if i not in perm_items]

    res1 = api_post("/memberships/import", {
        "sourceSystem": "FEISHU_BASE", "sourceScope": built["perm_scope"], "dryRun": False, "items": perm_items,
    })
    res2 = api_post("/memberships/import", {
        "sourceSystem": "FEISHU_BASE", "sourceScope": built["month_scope"], "dryRun": False, "items": month_items,
    })
    print("永久表导入结果:", {k: res1[k] for k in ("total", "created", "unchanged", "conflict", "skippedDeleted")})
    print("月费表导入结果:", {k: res2[k] for k in ("total", "created", "unchanged", "conflict", "skippedDeleted")})
    return 0


if __name__ == "__main__":
    sys.exit(main())
