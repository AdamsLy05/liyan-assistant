"""One-shot documentation governance for the Liyan assistant project.

The script moves documentation by category, rewrites Markdown/HTML links and
repository-relative paths, and creates the current documentation index.
It never deletes historical material.
"""

from __future__ import annotations

import re
import shutil
from pathlib import Path


PROJECT = Path(__file__).resolve().parents[2]
DOCS = PROJECT / "文档" / "理砚助手"


CURRENT = {
    "交付说明-2.1.0-beyond.md",
    "实施记录-2.1.0-beyond.md",
    "最终验收报告-2.1.0-beyond.md",
    "APK体积与完整性审计-2.1.0-beyond.md",
    "体验资源清单-2.1.0.md",
    "遗留问题清单-2.1.0-beyond.md",
}

LIVING_ROOT = {
    "COMPONENTS.md",
    "NAVIGATION.md",
    "ACCESSIBILITY.md",
    "数据与隐私清单.md",
    "环境报告-2026-12-08.md",
    "交接文档-2026-12-06.md",
}

ENGINEERING = {"项目清理记录-2026-12-11.md"}

DESIGN = {
    "设计审计-2026-12-08.md",
    "设计提案-2026-12-08.md",
    "BEYOND_UI资源研究-2.0.0.md",
}

DEVELOPMENT = {
    "故障记录-2026-12-06-黑屏.md",
    "开发日志-2026-12-06.md",
    "迁移完成报告-2026-12-06.md",
    "规范整改报告-5.0.0.md",
}

VERSION_RECORDS = {"更新日志-2.x.md"}


def destination(name: str) -> str | None:
    if name in LIVING_ROOT:
        return name
    if name in CURRENT:
        return f"当前版本-2.1.0/{name}"
    if name in ENGINEERING:
        return f"工程治理/{name}"
    if name in DESIGN:
        return f"设计与研究/{name}"
    if name in DEVELOPMENT:
        return f"开发记录/{name}"
    if name in VERSION_RECORDS:
        return f"版本记录/{name}"

    historical = "历史归档"
    if (
        re.search(r"(?:^|-)(?:1\.0|1\.1|1\.2)(?:\.|-)", name)
        or "基线保护-1.0.1" in name
        or "Skills安装与调用记录-1.1.0" in name
        or "UI动效改造报告-1.1.0" in name
        or "UI与导航改造说明-1.0.1" in name
    ):
        return f"{historical}/1.x/{name}"
    if (
        re.search(r"(?:2\.0\.0|2\.0\.1|2\.1\.0\.md)", name)
        or "折光实验室入口修复-2.0.1-beyond" in name
        or name.startswith("Showcase-2.0.0")
    ):
        return f"{historical}/2.x实验版/{name}"
    if re.search(r"(?:5\.0|6\.1|6\.2|7\.0|8\.0|9\.0)", name):
        return f"{historical}/5.x-9.x/{name}"
    if name.startswith(("发布说明-", "更新日志-", "安装包下载地址-")):
        return f"{historical}/版本记录/{name}"
    return f"{historical}/其他/{name}"


def move_docs() -> dict[Path, Path]:
    mapping: dict[Path, Path] = {}
    for src in sorted(DOCS.glob("*")):
        if src.is_dir():
            if src.name == "历史草稿":
                target_rel = "历史归档/设计草稿"
                dst_dir = DOCS / target_rel
                dst_dir.parent.mkdir(parents=True, exist_ok=True)
                if dst_dir.exists():
                    raise RuntimeError(f"destination exists: {dst_dir}")
                shutil.move(str(src), str(dst_dir))
                for nested in dst_dir.rglob("*"):
                    if nested.is_file():
                        old = src / nested.relative_to(dst_dir)
                        mapping[old.resolve()] = nested.resolve()
            continue
        if src.name == "README.md" and "理砚助手" in str(src):
            continue
        rel = destination(src.name)
        if rel is None or rel == src.name:
            mapping[src.resolve()] = src.resolve()
            continue
        dst = DOCS / rel
        dst.parent.mkdir(parents=True, exist_ok=True)
        if dst.exists():
            raise RuntimeError(f"destination exists: {dst}")
        shutil.move(str(src), str(dst))
        mapping[src.resolve()] = dst.resolve()
    return mapping


MARKDOWN_LINK = re.compile(r"(\]\(\s*)([^)\s]+)(\s*\))")
HTML_LINK = re.compile(r"""((?:href|src)=["'])([^"']+)(["'])""")


def rewrite_markdown_links(mapping: dict[Path, Path]) -> int:
    changed = 0
    for old, new in mapping.items():
        if not old.exists():
            # Source has moved; old is only the mapping key.
            pass
        if old.suffix.lower() not in {".md", ".html"}:
            continue
        if not new.exists():
            continue
        text = new.read_text(encoding="utf-8")

        def replace_target(match: re.Match[str]) -> str:
            raw = match.group(2).strip()
            if (
                not raw
                or raw.startswith(("http://", "https://", "mailto:", "#", "/", "C:", "Q:", "<"))
            ):
                return match.group(0)
            path_part, hash_part = (raw.split("#", 1) + [""])[:2] if "#" in raw else (raw, "")
            old_target = (old.parent / path_part).resolve()
            mapped = mapping.get(old_target)
            if mapped is None:
                return match.group(0)
            try:
                rewritten = Path(
                    __import__("os").path.relpath(mapped, new.parent)
                ).as_posix()
            except ValueError:
                return match.group(0)
            if hash_part:
                rewritten += "#" + hash_part
            return match.group(1) + rewritten + match.group(3)

        updated = MARKDOWN_LINK.sub(replace_target, text)
        if new.suffix.lower() == ".html":
            updated = HTML_LINK.sub(replace_target, updated)
        if updated != text:
            new.write_text(updated, encoding="utf-8")
            changed += 1
    return changed


def rewrite_raw_paths(mapping: dict[Path, Path]) -> int:
    replacements: list[tuple[str, str]] = []
    for old, new in mapping.items():
        if old == new:
            continue
        old_rel = old.relative_to(PROJECT).as_posix()
        new_rel = new.relative_to(PROJECT).as_posix()
        replacements.append((old_rel, new_rel))
        replacements.append((old_rel.replace("/", "\\"), new_rel.replace("/", "\\")))
    extensions = {".md", ".kt", ".kts", ".xml", ".ps1", ".bat", ".txt", ".html", ".json"}
    changed = 0
    excluded = {
        PROJECT / "理砚旧版",
        PROJECT / "参考",
        PROJECT / ".agents",
        PROJECT / "理砚助手" / "app" / "build",
    }
    for path in PROJECT.rglob("*"):
        if not path.is_file() or path.suffix.lower() not in extensions:
            continue
        if any(path == ex or ex in path.parents for ex in excluded):
            continue
        try:
            text = path.read_text(encoding="utf-8")
        except UnicodeDecodeError:
            continue
        updated = text
        for before, after in replacements:
            updated = updated.replace(before, after)
        if updated != text:
            path.write_text(updated, encoding="utf-8")
            changed += 1
    return changed


def write_indexes() -> None:
    (DOCS / "README.md").write_text(
        """# 理砚助手文档中心

> 更新时间：2026-12-11

## 当前权威入口

- `COMPONENTS.md`：组件分级、API 与使用边界。
- `NAVIGATION.md`：导航、返回行为和状态保留。
- `ACCESSIBILITY.md`：无障碍与自适应验收范围。
- `数据与隐私清单.md`：真实数据流、权限、备份与删除边界。
- `环境报告-2026-12-08.md`：当前构建、测试和 Q 盘工具链。
- `交接文档-2026-12-06.md`：长期架构与故障排查手册。

最高工程规范位于仓库根目录 `理砚开发规范文件/`，入口是 `AGENTS.md` 与 `MASTER_RULES.md`。

## 当前版本

- `当前版本-2.1.0/`：2.1.0-beyond 的交付说明、实施记录、最终验收、APK 审计、资源清单和遗留问题。
- `版本记录/更新日志-2.x.md`：当前 2.x 用户可见变更。
- `工程治理/`：目录清理与全仓库治理记录。

## 长期研究

- `设计与研究/`：设计审计、提案和 BEYOND UI 资源研究。
- `开发记录/`：故障、开发日志、迁移与规范整改记录。

## 历史资料

- `历史归档/1.x/`：1.x 版本记录、验收与专项报告。
- `历史归档/2.x实验版/`：2.0/2.0.1/旧 2.1 实验资料。
- `历史归档/5.x-9.x/`：LY Studio 与旧版本记录。
- `历史归档/版本记录/`：旧更新日志和发布说明。
- `历史归档/设计草稿/`：P1 草稿与旧设计规则。
- `历史归档/其他/`：无法归入以上分类的历史材料。
- `截图/`：按版本保存的 JVM 实际渲染证据；当前版本为 `2.1.0-beyond/`。

## 维护规则

1. 当前权威文档保持在根目录或 `当前版本-2.1.0/`，历史版本进入 `历史归档/`。
2. 新文档文件名表达主题与版本/日期，不使用“最终版2”“最新修改”等模糊名称。
3. 移动或重命名文档时必须同步更新 Markdown、代码注释和脚本中的路径引用。
4. 历史文档只归档，不因过期直接删除。
5. 新增长期规范必须先确认现有十份最高规范是否已覆盖，避免建立第二权威来源。
""",
        encoding="utf-8",
    )
    archive = DOCS / "历史归档"
    archive.mkdir(exist_ok=True)
    (archive / "README.md").write_text(
        """# 历史归档说明

本目录保存不再作为当前权威入口、但仍具有开发历史和决策价值的资料。

- 归档内容不代表当前实现。
- 当前架构与产品结论以 `文档/理砚助手/README.md` 列出的权威文档为准。
- 归档文件不删除，除非确认存在完全相同且无独立价值的重复副本。
""",
        encoding="utf-8",
    )


def main() -> None:
    before = {p.relative_to(DOCS).as_posix() for p in DOCS.glob("*") if p.is_file()}
    mapping = move_docs()
    link_files = rewrite_markdown_links(mapping)
    raw_files = rewrite_raw_paths(mapping)
    write_indexes()
    moved = [
        (old.relative_to(PROJECT).as_posix(), new.relative_to(PROJECT).as_posix())
        for old, new in mapping.items()
        if old != new
    ]
    print(f"moved={len(moved)} markdown_rewritten={link_files} raw_files_rewritten={raw_files}")
    for old, new in moved:
        print(f"{old} -> {new}")


if __name__ == "__main__":
    main()
