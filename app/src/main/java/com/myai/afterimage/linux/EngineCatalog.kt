/* ===== 理砚·SIGN-BEGIN =====
 * 理砚助手 · 本地 AI 工作与记录空间
 * 作者：李炎（AdamsLy） · 原创作品，保留署名权
===== 理砚·SIGN-END ===== */
package com.myai.afterimage.linux

/**
 * 引擎组件目录。
 *
 * 名称与描述保留中英双份，避免把会频繁扩充的组件目录散落进数百个字符串键。
 * 包名全部来自固定代码，不接受模型或用户拼接；安装器仍会逐项校验。
 */
enum class EngineCategory(val zh: String, val en: String) {
    BASE("基础环境", "Base runtime"),
    DATA("数据与计算", "Data & compute"),
    OFFICE("文档办公", "Documents & office"),
    PDF("PDF 工具", "PDF tools"),
    IMAGE("图片处理", "Image processing"),
    AUDIO("音视频", "Audio & video"),
    OCR("OCR", "OCR"),
    DEV("开发工具", "Developer tools"),
    NETWORK("网络与数据", "Network & data"),
    OTHER("其他", "Other")
}

data class EngineComponent(
    val id: String,
    val category: EngineCategory,
    val titleZh: String,
    val titleEn: String,
    val descriptionZh: String,
    val descriptionEn: String,
    val aptPackages: List<String>,
    val pipPackages: List<String> = emptyList(),
    val estimatedBytes: Long,
    val dependencies: List<String> = listOf("base")
) {
    val title: String get() = if (java.util.Locale.getDefault().language == "en") titleEn else titleZh
    val description: String get() = if (java.util.Locale.getDefault().language == "en") descriptionEn else descriptionZh
}

object EngineCatalog {
    val base = EngineComponent(
        id = "base",
        category = EngineCategory.BASE,
        titleZh = "基础运行环境",
        titleEn = "Base runtime",
        descriptionZh = "bash、coreutils、python3、pip、curl、git、unzip、tar",
        descriptionEn = "bash, coreutils, python3, pip, curl, git, unzip, tar",
        aptPackages = listOf(
            "bash", "coreutils", "python3", "python3-pip", "curl", "git", "unzip", "tar", "ca-certificates"
        ),
        estimatedBytes = 95L * 1024 * 1024,
        dependencies = emptyList()
    )

    val components: List<EngineComponent> = listOf(
        base,
        EngineComponent("numpy", EngineCategory.DATA, "NumPy", "NumPy", "数组、矩阵与数值计算", "Arrays, matrices and numerical computing", listOf("python3-numpy"), estimatedBytes = 18L * 1024 * 1024),
        EngineComponent("pandas", EngineCategory.DATA, "Pandas", "Pandas", "表格数据清理、分析与导入导出", "Tabular data cleaning, analysis and I/O", listOf("python3-pandas"), estimatedBytes = 45L * 1024 * 1024),
        EngineComponent("matplotlib", EngineCategory.DATA, "Matplotlib", "Matplotlib", "科研图表与图片输出", "Scientific charts and image output", listOf("python3-matplotlib"), estimatedBytes = 38L * 1024 * 1024),
        EngineComponent("scipy", EngineCategory.DATA, "SciPy", "SciPy", "科学计算、优化与信号处理", "Scientific computing, optimization and signals", listOf("python3-scipy"), estimatedBytes = 72L * 1024 * 1024),
        EngineComponent("sqlite", EngineCategory.DATA, "SQLite CLI", "SQLite CLI", "命令行数据库查询与维护", "Command-line database query and maintenance", listOf("sqlite3"), estimatedBytes = 2L * 1024 * 1024),

        EngineComponent("docx", EngineCategory.OFFICE, "Word 文档", "Word documents", "python-docx：创建与编辑 DOCX", "python-docx: create and edit DOCX", listOf("python3-docx"), estimatedBytes = 4L * 1024 * 1024),
        EngineComponent("pptx", EngineCategory.OFFICE, "PowerPoint", "PowerPoint", "python-pptx：创建与编辑 PPTX", "python-pptx: create and edit PPTX", listOf("python3-pptx"), estimatedBytes = 5L * 1024 * 1024),
        EngineComponent("openpyxl", EngineCategory.OFFICE, "Excel 工作簿", "Excel workbooks", "openpyxl：读写 XLSX 与公式", "openpyxl: read/write XLSX and formulas", listOf("python3-openpyxl"), estimatedBytes = 6L * 1024 * 1024),
        EngineComponent("pandoc", EngineCategory.OFFICE, "Pandoc", "Pandoc", "多种文档格式互转", "Convert between document formats", listOf("pandoc"), estimatedBytes = 32L * 1024 * 1024),
        EngineComponent("libreoffice", EngineCategory.OFFICE, "LibreOffice 无头版", "LibreOffice headless", "Office 格式转换，体积较大", "Office format conversion; large download", listOf("libreoffice-nogui"), estimatedBytes = 360L * 1024 * 1024),

        EngineComponent("poppler", EngineCategory.PDF, "Poppler / pdftotext", "Poppler / pdftotext", "PDF 文本与页面信息提取", "Extract PDF text and page information", listOf("poppler-utils"), estimatedBytes = 14L * 1024 * 1024),
        EngineComponent("pypdf", EngineCategory.PDF, "pypdf", "pypdf", "PDF 合并、拆分与内容处理", "Merge, split and process PDF", listOf("python3-pypdf"), estimatedBytes = 4L * 1024 * 1024),
        EngineComponent("qpdf", EngineCategory.PDF, "qpdf", "qpdf", "PDF 结构修复、加密与解密", "Repair, encrypt and decrypt PDF", listOf("qpdf"), estimatedBytes = 5L * 1024 * 1024),

        EngineComponent("pillow", EngineCategory.IMAGE, "Pillow", "Pillow", "Python 图片处理库", "Python image processing", listOf("python3-pil"), estimatedBytes = 5L * 1024 * 1024),
        EngineComponent("imagemagick", EngineCategory.IMAGE, "ImageMagick", "ImageMagick", "批量缩放、格式转换与合成", "Batch resize, convert and compose", listOf("imagemagick"), estimatedBytes = 28L * 1024 * 1024),
        EngineComponent("exiftool", EngineCategory.IMAGE, "ExifTool", "ExifTool", "读取与写入图片元数据", "Read and write image metadata", listOf("libimage-exiftool-perl"), estimatedBytes = 18L * 1024 * 1024),

        EngineComponent("ffmpeg", EngineCategory.AUDIO, "FFmpeg", "FFmpeg", "音视频转码、抽帧与合并", "Transcode, extract and merge audio/video", listOf("ffmpeg"), estimatedBytes = 125L * 1024 * 1024),

        EngineComponent("tesseract", EngineCategory.OCR, "Tesseract + 简体中文", "Tesseract + Chinese", "OCR 引擎与简体中文语言包", "OCR engine with Simplified Chinese data", listOf("tesseract-ocr", "tesseract-ocr-chi-sim"), estimatedBytes = 32L * 1024 * 1024),

        EngineComponent("nodejs", EngineCategory.DEV, "Node.js", "Node.js", "JavaScript 运行时与 npm", "JavaScript runtime and npm", listOf("nodejs"), estimatedBytes = 55L * 1024 * 1024),
        EngineComponent("buildtools", EngineCategory.DEV, "C/C++ 编译工具链", "C/C++ build tools", "gcc、make、cmake", "gcc, make and cmake", listOf("gcc", "make", "cmake"), estimatedBytes = 110L * 1024 * 1024),

        EngineComponent("jq", EngineCategory.NETWORK, "jq", "jq", "命令行 JSON 查询与转换", "Command-line JSON query and transform", listOf("jq"), estimatedBytes = 2L * 1024 * 1024),
        EngineComponent("yq", EngineCategory.NETWORK, "yq", "yq", "YAML/JSON/XML 查询与转换", "YAML/JSON/XML query and transform", listOf("yq"), estimatedBytes = 3L * 1024 * 1024),
        EngineComponent("ripgrep", EngineCategory.NETWORK, "ripgrep", "ripgrep", "高速文本检索", "Fast text search", listOf("ripgrep"), estimatedBytes = 3L * 1024 * 1024),
        EngineComponent("wget", EngineCategory.NETWORK, "wget", "wget", "命令行文件下载", "Command-line file download", listOf("wget"), estimatedBytes = 2L * 1024 * 1024),
        EngineComponent("ssh", EngineCategory.NETWORK, "OpenSSH Client", "OpenSSH Client", "ssh、scp、sftp 客户端", "ssh, scp and sftp clients", listOf("openssh-client"), estimatedBytes = 6L * 1024 * 1024),

        EngineComponent("formulas", EngineCategory.OTHER, "Excel 公式计算", "Excel formulas", "Python formulas 库", "Python formulas library", emptyList(), listOf("formulas"), estimatedBytes = 8L * 1024 * 1024)
    )

    val byId: Map<String, EngineComponent> = components.associateBy { it.id }
    val fullSelection: Set<String> = components.filterNot { it.id == base.id }.map { it.id }.toSet()

    fun resolveSelection(ids: Set<String>): List<EngineComponent> {
        val selected = ids.mapNotNull(byId::get).toMutableSet()
        if (selected.any { it.aptPackages.isNotEmpty() || it.pipPackages.isNotEmpty() }) selected += base
        var changed = true
        while (changed) {
            changed = false
            selected.toList().forEach { component ->
                component.dependencies.mapNotNull(byId::get).forEach { dependency ->
                    if (selected.add(dependency)) changed = true
                }
            }
        }
        return components.filter { it.id in selected.map(EngineComponent::id) }
    }
}

