"""契约校验脚本。

校验内容：
1. avro 文件可解析、顶层 record 含 schemaVersion + traceId 字段
2. proto 文件 syntax 行存在、package 命名规范
3. openapi 文件可解析
4. errors 字典 code 唯一
"""
from __future__ import annotations

import json
import re
import sys
from pathlib import Path
from typing import List, Tuple

try:
    import yaml  # type: ignore
except ImportError:
    print("[FATAL] pyyaml not installed. Run: pip install pyyaml", file=sys.stderr)
    sys.exit(2)

REPO_ROOT = Path(__file__).resolve().parent.parent

REQUIRED_AVRO_FIELDS = {"schemaVersion", "traceId"}
PROTO_PACKAGE_PATTERN = re.compile(r"^package\s+com\.quantumtrade\.contracts\.[a-z0-9_.]+;", re.MULTILINE)


def validate_avro() -> Tuple[int, List[str]]:
    errors: List[str] = []
    files = sorted((REPO_ROOT / "avro").glob("*.avsc"))
    for f in files:
        try:
            schema = json.loads(f.read_text(encoding="utf-8"))
        except json.JSONDecodeError as e:
            errors.append(f"[avro] {f.name}: 非合法 JSON：{e}")
            continue
        if schema.get("type") != "record":
            errors.append(f"[avro] {f.name}: 顶层必须是 record")
            continue
        field_names = {fd.get("name") for fd in schema.get("fields", [])}
        missing = REQUIRED_AVRO_FIELDS - field_names
        if missing:
            errors.append(f"[avro] {f.name}: 缺少必填字段 {missing}")
    return len(files), errors


def validate_proto() -> Tuple[int, List[str]]:
    errors: List[str] = []
    files = sorted((REPO_ROOT / "proto").glob("*.proto"))
    for f in files:
        text = f.read_text(encoding="utf-8")
        if 'syntax = "proto3";' not in text:
            errors.append(f"[proto] {f.name}: 必须声明 syntax = \"proto3\";")
        if not PROTO_PACKAGE_PATTERN.search(text):
            errors.append(f"[proto] {f.name}: package 必须以 com.quantumtrade.contracts. 开头")
    return len(files), errors


def validate_openapi() -> Tuple[int, List[str]]:
    errors: List[str] = []
    files = sorted((REPO_ROOT / "openapi").glob("*.yaml")) + sorted((REPO_ROOT / "openapi").glob("*.yml"))
    for f in files:
        try:
            spec = yaml.safe_load(f.read_text(encoding="utf-8"))
        except yaml.YAMLError as e:
            errors.append(f"[openapi] {f.name}: YAML 解析失败：{e}")
            continue
        if not isinstance(spec, dict):
            errors.append(f"[openapi] {f.name}: 顶层应为对象")
            continue
        if "openapi" not in spec:
            errors.append(f"[openapi] {f.name}: 缺少 openapi 版本字段")
        # 强制要求 ErrorResponse / ApiResponse 含 disclaimer
        schemas = spec.get("components", {}).get("schemas", {})
        api_resp = schemas.get("ApiResponse")
        if api_resp:
            required = set(api_resp.get("required", []))
            if "disclaimer" not in required:
                errors.append(f"[openapi] {f.name}: ApiResponse 必须把 disclaimer 列为 required")
    return len(files), errors


def validate_errors() -> Tuple[int, List[str]]:
    errors: List[str] = []
    f = REPO_ROOT / "errors" / "error-codes.yaml"
    if not f.exists():
        return 0, [f"[errors] {f} 不存在"]
    spec = yaml.safe_load(f.read_text(encoding="utf-8"))
    codes = spec.get("codes", [])
    seen = set()
    for c in codes:
        code = c.get("code")
        if not code:
            errors.append(f"[errors] 存在没有 code 字段的条目：{c}")
            continue
        if code in seen:
            errors.append(f"[errors] 重复的错误码：{code}")
        seen.add(code)
        for required in ("httpStatus", "level", "message"):
            if required not in c:
                errors.append(f"[errors] {code} 缺少字段 {required}")
    return len(codes), errors


def main() -> int:
    overall_errors: List[str] = []

    avro_count, avro_errors = validate_avro()
    proto_count, proto_errors = validate_proto()
    openapi_count, openapi_errors = validate_openapi()
    errors_count, errors_errors = validate_errors()

    overall_errors.extend(avro_errors)
    overall_errors.extend(proto_errors)
    overall_errors.extend(openapi_errors)
    overall_errors.extend(errors_errors)

    if overall_errors:
        print("[FAIL] 契约校验未通过：")
        for e in overall_errors:
            print(f"  - {e}")
        return 1

    print(f"[OK] avro:    {avro_count} file(s) parsed, schemaVersion/traceId present")
    print(f"[OK] proto:   {proto_count} file(s) parsed")
    print(f"[OK] openapi: {openapi_count} file(s) parsed")
    print(f"[OK] errors:  {errors_count} code(s), unique")
    print("[OK] all contracts validated.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
