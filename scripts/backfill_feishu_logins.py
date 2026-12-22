#!/usr/bin/env python3
"""
飞书「软件购买记录」结构化登录方式回填脚本（v2.9.4+）。

安全原则：
1. 调用 migrate_feishu_memberships.fetch_feishu_table() 拉取飞书表到内存，并在 finally 中删除临时导出目录。
2. 仅提取 email / phone / 快捷登录渠道（WECHAT/ALIPAY/GOOGLE/GITHUB/独立 QQ）以及不含密码关键词的安全账号名。
3. 严格剥离「通用密码 / 密码 / 口令 / pwd / password / pass / token」及其后的所有字符，绝不写入 DigiLedger，也绝不打印明文账号、邮箱、手机号或密码。
4. 默认 --dry-run 输出脱敏计划；附加 --apply --prompt-login 调用常规接口 PUT /api/memberships/{id} 与 POST /api/settings/membership/login-presets（无需开启导入开关）。
"""
import argparse
import getpass
import http.cookiejar
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
from collections import Counter
from typing import Any, Dict, List, Optional, Tuple

SCRIPT_DIR = os.path.dirname(os.path.abspath(__file__))
if SCRIPT_DIR not in sys.path:
    sys.path.insert(0, SCRIPT_DIR)

from migrate_feishu_memberships import (
    MONTHLY_TABLE_ID,
    PERMANENT_TABLE_ID,
    fetch_feishu_table,
)

MD_MAILTO_RE = re.compile(r"\[([^\]]+)\]\(mailto:[^)\s]+\)", re.I)
EMAIL_RE = re.compile(r"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}")
PHONE_RE = re.compile(r"(?<!\d)1[3-9]\d{9}(?!\d)")
PWD_KW_RE = re.compile(r"(通用\s*密码|密码|口令|password|passwd|pwd|pass|token)", re.I)

PROVIDER_PATTERNS: List[Tuple[str, re.Pattern[str], Optional[str]]] = [
    ("WECHAT", re.compile(r"(微信|wechat|weixin)", re.I), None),
    ("ALIPAY", re.compile(r"(支付宝|alipay)", re.I), None),
    ("GOOGLE", re.compile(r"(谷歌|google)", re.I), None),
    ("GITHUB", re.compile(r"github", re.I), None),
    ("OTHER", re.compile(r"(?<![A-Za-z0-9@._])QQ(?![A-Za-z0-9._])", re.I), "QQ"),
]


def parse_login_field(raw: Any) -> Optional[Dict[str, Any]]:
    """从飞书「账号」单元格安全解析结构化登录方式，返回含 payload 和脱敏 meta 的 dict。"""
    if raw is None:
        return None
    s = str(raw).strip()
    if not s:
        return None

    # 展开 markdown mailto 链接，避免重复提取
    cleaned = MD_MAILTO_RE.sub(r"\1", s)

    # 先剥离密码关键词及后续所有内容，确保绝不可能泄漏到任何字段
    dropped_pwd_hint = False
    pwd_match = PWD_KW_RE.search(cleaned)
    if pwd_match:
        dropped_pwd_hint = True
        cleaned = cleaned[:pwd_match.start()]

    # 提取邮箱（保留首次出现的原始写法，按小写去重）
    emails: List[str] = []
    seen_emails = set()
    for em in EMAIL_RE.findall(cleaned):
        low = em.lower()
        if low not in seen_emails:
            seen_emails.add(low)
            emails.append(em)
    rem = EMAIL_RE.sub(" ", cleaned)

    # 提取手机号（去重）
    phones: List[str] = []
    for ph in PHONE_RE.findall(rem):
        if ph not in phones:
            phones.append(ph)
    rem = PHONE_RE.sub(" ", rem)

    # 提取快捷登录渠道（严格在剔除邮箱后匹配，防止 @qq.com 误判为 QQ 快捷登录）
    providers: List[str] = []
    quick_other: Optional[str] = None
    for code, pat, other_label in PROVIDER_PATTERNS:
        if pat.search(rem):
            if code not in providers:
                providers.append(code)
            if code == "OTHER" and other_label and not quick_other:
                quick_other = other_label
            rem = pat.sub(" ", rem)

    # 清理常见分隔符与「通用」提示词
    dropped_generic_hint = bool(re.search(r"通用", rem))
    rem = re.sub(r"通用", " ", rem)
    rem = re.sub(r"[\s/,，、;；|()（）\[\]{}:：\-—]+", " ", rem).strip()

    # 若剥离前存在密码关键词，对剩余未知文本保持保守：不再作为 loginAccount 写入
    login_account: Optional[str] = None
    if rem and not dropped_pwd_hint:
        login_account = rem[:128]

    payload: Dict[str, Any] = {}
    if login_account:
        payload["loginAccount"] = login_account
    if emails:
        payload["loginEmail"] = emails[0][:200]
    if phones:
        payload["loginPhone"] = phones[0][:64]
    if providers:
        payload["quickLoginProviders"] = providers
        if "OTHER" in providers and quick_other:
            payload["quickLoginOther"] = quick_other[:100]

    if not payload:
        return None

    return {
        "payload": payload,
        "extra_emails": emails[1:],
        "extra_phones": phones[1:],
        "meta": {
            "has_account": bool(login_account),
            "account_len": len(login_account) if login_account else 0,
            "has_email": bool(emails),
            "email_domain": emails[0].split("@")[1].lower() if emails else None,
            "has_phone": bool(phones),
            "providers": providers,
            "dropped_pwd_hint": dropped_pwd_hint,
            "dropped_generic_hint": dropped_generic_hint,
            "extra_email_count": max(0, len(emails) - 1),
            "extra_phone_count": max(0, len(phones) - 1),
        },
    }


def collect_plans() -> Tuple[List[Dict[str, Any]], List[Dict[str, str]]]:
    """拉取飞书两表，生成每条会员的脱敏回填计划和去重后的常用登录信息预设清单。"""
    plans: List[Dict[str, Any]] = []
    email_counts: Counter[str] = Counter()
    phone_counts: Counter[str] = Counter()
    account_counts: Counter[str] = Counter()
    email_canonical: Dict[str, str] = {}

    for table_label, table_id in (("永久", PERMANENT_TABLE_ID), ("月费", MONTHLY_TABLE_ID)):
        rows = fetch_feishu_table(table_id)
        for row in rows:
            name = str(row.get("名称") or "").strip()
            if not name:
                continue
            parsed = parse_login_field(row.get("账号"))
            if not parsed:
                continue
            p = parsed["payload"]
            if "loginEmail" in p:
                low = p["loginEmail"].lower()
                email_canonical.setdefault(low, p["loginEmail"])
                email_counts[low] += 1
            if "loginPhone" in p:
                phone_counts[p["loginPhone"]] += 1
            if "loginAccount" in p:
                account_counts[p["loginAccount"]] += 1
            plans.append({
                "table": table_label,
                "name": name,
                "payload": p,
                "meta": parsed["meta"],
            })

    presets: List[Dict[str, str]] = []
    for idx, (low, cnt) in enumerate(email_counts.most_common(), start=1):
        val = email_canonical[low]
        domain = low.split("@")[1]
        presets.append({
            "presetType": "EMAIL",
            "label": f"{domain} 邮箱（{cnt}处）",
            "value": val,
            "sort": str(idx * 10),
        })
    for idx, (ph, cnt) in enumerate(phone_counts.most_common(), start=1):
        presets.append({
            "presetType": "PHONE",
            "label": f"常用手机（{cnt}处）",
            "value": ph,
            "sort": str(idx * 10),
        })
    for idx, (acct, cnt) in enumerate(account_counts.most_common(), start=1):
        presets.append({
            "presetType": "ACCOUNT",
            "label": f"飞书迁移账号（{cnt}处）",
            "value": acct,
            "sort": str(idx * 10),
        })
    return plans, presets


def print_masked_plan(plans: List[Dict[str, Any]], presets: List[Dict[str, str]]) -> None:
    print(f"扫描完成：共识别 {len(plans)} 条含登录信息的飞书记录（零明文输出）")
    print("-" * 72)
    for item in plans:
        m = item["meta"]
        parts: List[str] = []
        if m["has_email"]:
            parts.append(f"EMAIL(@{m['email_domain']})")
        if m["has_phone"]:
            parts.append("PHONE")
        if m["providers"]:
            parts.append(f"QUICK({','.join(m['providers'])})")
        if m["has_account"]:
            parts.append(f"ACCOUNT(len={m['account_len']})")
        notes: List[str] = []
        if m["dropped_pwd_hint"]:
            notes.append("已剥离密码提示词")
        elif m["dropped_generic_hint"]:
            notes.append("已剥离「通用」")
        if m["extra_email_count"] or m["extra_phone_count"]:
            notes.append(f"忽略多余邮箱/手机:{m['extra_email_count']}/{m['extra_phone_count']}")
        note_str = f"  [{'; '.join(notes)}]" if notes else ""
        print(f"  - [{item['table']}] {item['name']}: {' + '.join(parts)}{note_str}")

    preset_counts = Counter(p["presetType"] for p in presets)
    print("-" * 72)
    print(
        f"拟补建常用登录信息预设：EMAIL {preset_counts.get('EMAIL', 0)} 条 / "
        f"PHONE {preset_counts.get('PHONE', 0)} 条 / "
        f"ACCOUNT {preset_counts.get('ACCOUNT', 0)} 条（默认仅导入 EMAIL/PHONE，"
        f"如需同时导入 ACCOUNT 请加 --include-account-presets）"
    )


def main() -> int:
    parser = argparse.ArgumentParser(description="飞书数字会员结构化登录方式安全回填工具")
    parser.add_argument("--api-base", default="http://10.0.1.30:4801/api", help="DigiLedger API 基地址")
    parser.add_argument("--cookie", default=os.environ.get("DL_SESSION_COOKIE", ""), help="登录会话 Cookie")
    parser.add_argument("--csrf", default=os.environ.get("DL_CSRF_TOKEN", ""), help="CSRF Header 值")
    parser.add_argument("--prompt-login", action="store_true", help="在本机交互输入 DigiLedger 登录密码（隐藏回显，不落盘）")
    parser.add_argument("--overwrite", action="store_true", help="若会员已有结构化登录信息则覆盖（默认跳过已有值）")
    parser.add_argument("--skip-presets", action="store_true", help="跳过写入常用登录信息预设")
    parser.add_argument("--include-account-presets", action="store_true", help="同时把飞书中的 ACCOUNT 值写入常用登录信息预设")
    parser.add_argument("--apply", action="store_true", help="实际写入后端（常规接口，无需开启导入开关）")
    args = parser.parse_args()

    plans, presets = collect_plans()
    print_masked_plan(plans, presets)

    if not args.apply:
        print("\n[dry-run] 未写入后端。确认无误后附加 --apply --prompt-login 执行。")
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

    def api_req(method: str, path: str, payload: Optional[Dict[str, Any]] = None) -> Any:
        data = json.dumps(payload, ensure_ascii=False).encode("utf-8") if payload is not None else None
        req = urllib.request.Request(f"{base}{path}", data=data, headers=build_headers(), method=method)
        try:
            with opener.open(req, timeout=30) as resp:
                body = json.loads(resp.read().decode("utf-8"))
        except urllib.error.HTTPError as exc:
            detail_msg = ""
            try:
                err_body = json.loads(exc.read().decode("utf-8"))
                detail_msg = f" - {err_body.get('msg')}" if err_body.get("msg") else ""
            except Exception:
                pass
            raise RuntimeError(f"{method} {path} HTTP {exc.code}{detail_msg}") from exc
        if body.get("code") != 200:
            raise RuntimeError(f"{method} {path} 失败: {body.get('msg')}")
        return body.get("data")

    if args.prompt_login:
        status_data = api_req("GET", "/auth/status")
        csrf_token = (status_data or {}).get("csrfToken") or ""
        if not (status_data or {}).get("authenticated"):
            env_pwd = os.environ.get("DL_AUTH_PASSWORD")
            for attempt in range(1, 4):
                pwd = env_pwd if (env_pwd and attempt == 1) else getpass.getpass(
                    "DigiLedger 登录密码（输入不回显，Windows 若粘贴无效请手动输入）: "
                )
                pwd = pwd.rstrip("\r\n")
                if not pwd:
                    print("未读取到输入，请重试。")
                    continue
                try:
                    login_data = api_req("POST", "/auth/login", {"password": pwd})
                    csrf_token = (login_data or {}).get("csrfToken") or csrf_token
                    print("\n登录成功，已获取内存会话。")
                    break
                except RuntimeError as exc:
                    if "HTTP 401" in str(exc) and attempt < 3:
                        print(f"\n登录失败：{exc}（剩余重试 {3 - attempt} 次）")
                        env_pwd = None
                        continue
                    raise
            else:
                raise RuntimeError("连续未成功登录，已退出。")

    # 分页拉取全部现有数字会员（仅 id/name）
    by_name: Dict[str, List[int]] = {}
    page = 1
    total = None
    fetched = 0
    while total is None or fetched < total:
        res = api_req("GET", f"/memberships?page={page}&pageSize=100")
        items = (res or {}).get("items") or []
        total = int((res or {}).get("total") or 0)
        if not items:
            break
        for it in items:
            nm = str(it.get("name") or "").strip()
            by_name.setdefault(nm, []).append(int(it["id"]))
        fetched += len(items)
        page += 1

    print(f"已读取线上会员 {fetched} 条（目标总计 {total} 条）")

    updated = 0
    skipped_existing = 0
    missing: List[str] = []
    ambiguous: List[str] = []

    for item in plans:
        name = item["name"]
        ids = by_name.get(name) or []
        if not ids:
            missing.append(name)
            continue
        if len(ids) > 1:
            ambiguous.append(f"{name}({len(ids)})")
            continue
        mid = ids[0]
        detail = api_req("GET", f"/memberships/{mid}") or {}
        has_structured = any([
            detail.get("loginAccount"),
            detail.get("loginEmail"),
            detail.get("loginPhone"),
            detail.get("quickLoginProviders"),
        ])
        if has_structured and not args.overwrite:
            skipped_existing += 1
            continue
        api_req("PUT", f"/memberships/{mid}", item["payload"])
        updated += 1

    print(f"会员登录信息回填完成：更新 {updated} 条 / 跳过已有 {skipped_existing} 条")
    if missing:
        print(f"未匹配到会员名（跳过）: {', '.join(missing)}")
    if ambiguous:
        print(f"匹配到多条同名会员（跳过）: {', '.join(ambiguous)}")

    if not args.skip_presets:
        allowed_types = {"EMAIL", "PHONE"}
        if args.include_account_presets:
            allowed_types.add("ACCOUNT")
        existing_presets = api_req("GET", "/settings/membership/login-presets") or []
        existing_keys = {
            (str(ep.get("presetType") or "").upper(), str(ep.get("value") or "").strip())
            for ep in existing_presets
        }
        created_presets = 0
        skipped_presets = 0
        for p in presets:
            if p["presetType"] not in allowed_types:
                continue
            key = (p["presetType"], p["value"])
            if key in existing_keys:
                skipped_presets += 1
                continue
            api_req("POST", "/settings/membership/login-presets", {
                "presetType": p["presetType"],
                "label": p["label"],
                "value": p["value"],
                "sort": int(p["sort"]),
            })
            existing_keys.add(key)
            created_presets += 1
        print(f"常用登录信息预设同步完成：新增 {created_presets} 条 / 已存在跳过 {skipped_presets} 条")

    return 0


if __name__ == "__main__":
    sys.exit(main())
