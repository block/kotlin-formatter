package xyz.block.kotlinformatter

import org.jetbrains.kotlinx.ktfmt.format.FileType as KtfmtFileType
import org.jetbrains.kotlinx.ktfmt.format.Formatter as KtfmtFormatter
import org.jetbrains.kotlinx.ktfmt.format.FormattingOptions
import org.jetbrains.kotlinx.ktfmt.format.KotlinCode

interface Formatter {
  enum class FileType {
    REGULAR,
    SCRIPT;

    companion object {
      fun forFileName(fileName: String): FileType = if (fileName.endsWith(".kts")) SCRIPT else REGULAR
    }
  }

  fun format(code: String, fileType: FileType): String
}

class Ktfmt : Formatter {
  override fun format(code: String, fileType: Formatter.FileType): String {
    val ktfmtFileType = when (fileType) {
      Formatter.FileType.REGULAR -> KtfmtFileType.REGULAR
      Formatter.FileType.SCRIPT -> KtfmtFileType.SCRIPT
    }
    return KtfmtFormatter.format(formattingStyle, KotlinCode(code, ktfmtFileType))
  }

  companion object {
    private const val MAX_WIDTH: Int = 120
    private val formattingStyle: FormattingOptions = KtfmtFormatter.GOOGLE_FORMAT.toBuilder().maxWidth(MAX_WIDTH).build()
  }
}
