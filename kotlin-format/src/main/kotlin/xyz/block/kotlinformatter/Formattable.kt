package xyz.block.kotlinformatter

internal sealed interface Formattable {
  fun name(): String

  fun read(): String

  fun write(content: String)
}
