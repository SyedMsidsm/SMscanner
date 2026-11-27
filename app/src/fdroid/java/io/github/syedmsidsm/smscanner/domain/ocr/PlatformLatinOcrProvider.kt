package io.github.syedmsidsm.smscanner.domain.ocr

/**
 * F-Droid flavor has no Google ML Kit libraries (SPEC 5.4).
 */
class PlatformLatinOcrProvider : LatinOcrProvider {
    override fun createOrNull(): OcrEngine? = null
}
