"""因子目录校验脚本。

校验项：
1. 所有 YAML 符合 JSON Schema
2. id 全局唯一
3. status=online 时 pit_safe 必须为 true、必须有 evaluation
4. status=deprecated 必须填 deprecated_at
5. inputs.depends_on 引用的上游因子必须存在
"""
from __future__ import annotations

import datetime as dt
import json
import sys
from pathlib import Path
from typing import Any, Dict, List, Set, Tuple

try:
    import yaml  # type: ignore
except ImportError:
    print("[FATAL] pyyaml not installed. Run: pip install pyyaml jsonschema", file=sys.stderr)
    sys.exit(2)

try:
    from jsonschema import Draft202012Validator  # type: ignore
except ImportError:
    print("[FATAL] jsonschema not installed. Run: pip install jsonschema", file=sys.stderr)
    sys.exit(2)


REPO_ROOT = Path(__file__).resolve().parent.parent
SCHEMA_PATH = REPO_ROOT / "schema" / "factor.schema.json"
FACTORS_DIR = REPO_ROOT / "factors"


def _normalize(value: Any) -> Any:
    """递归把 datetime/date 转为 ISO 字符串，匹配 schema 的 format: date / date-time。"""
    if isinstance(value, dict):
        return {k: _normalize(v) for k, v in value.items()}
    if isinstance(value, list):
        return [_normalize(v) for v in value]
    if isinstance(value, dt.datetime):
        return value.isoformat()
    if isinstance(value, dt.date):
        return value.isoformat()
    return value


def load_schema() -> Draft202012Validator:
    schema = json.loads(SCHEMA_PATH.read_text(encoding="utf-8"))
    Draft202012Validator.check_schema(schema)
    return Draft202012Validator(schema)


def collect_factors() -> List[Tuple[Path, dict]]:
    results: List[Tuple[Path, dict]] = []
    for f in sorted(FACTORS_DIR.rglob("*.yaml")):
        try:
            data = yaml.safe_load(f.read_text(encoding="utf-8"))
        except yaml.YAMLError as e:
            print(f"[FAIL] {f.relative_to(REPO_ROOT)}: YAML 解析失败：{e}")
            sys.exit(1)
        if not isinstance(data, dict):
            print(f"[FAIL] {f.relative_to(REPO_ROOT)}: 顶层不是对象")
            sys.exit(1)
        results.append((f, _normalize(data)))
    return results


def validate() -> int:
    validator = load_schema()
    factors = collect_factors()
    errors: List[str] = []

    seen_ids: Dict[str, Path] = {}
    all_ids: Set[str] = set()

    for path, data in factors:
        rel = path.relative_to(REPO_ROOT)
        schema_errors = sorted(validator.iter_errors(data), key=lambda e: list(e.path))
        for e in schema_errors:
            loc = "/".join(str(p) for p in e.path) or "<root>"
            errors.append(f"[schema] {rel} :: {loc} → {e.message}")

        fid = data.get("id")
        if fid:
            if fid in seen_ids:
                errors.append(f"[unique] 重复 id={fid}：{seen_ids[fid]} 与 {rel}")
            else:
                seen_ids[fid] = rel
                all_ids.add(fid)

    # 二次：依赖闭环校验
    for path, data in factors:
        rel = path.relative_to(REPO_ROOT)
        depends_on = (data.get("inputs") or {}).get("depends_on") or []
        for dep in depends_on:
            dep_id = dep.get("factor_id")
            if dep_id and dep_id not in all_ids:
                errors.append(f"[deps] {rel}: depends_on 引用了不存在的因子 {dep_id}")

    if errors:
        print("[FAIL] 因子目录校验未通过：")
        for e in errors:
            print(f"  - {e}")
        return 1

    by_status: Dict[str, int] = {}
    for _, data in factors:
        by_status[data.get("status", "?")] = by_status.get(data.get("status", "?"), 0) + 1
    print(f"[OK] 共 {len(factors)} 个因子，全部通过校验。")
    print(f"[OK] 按状态统计：{by_status}")
    return 0


if __name__ == "__main__":
    sys.exit(validate())
