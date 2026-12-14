package com.example.ui.components

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Lightweight inline Material 24dp vector icons replacing the ~18MB material-icons-extended artifact
 * to keep the APK size minimal while keeping crisp icons across all screens.
 */
object AppIcons {
    val QrCodeScanner: ImageVector by lazy {
        materialIcon(name = "QrCodeScanner") {
            materialPath {
                moveTo(9.5f, 6.5f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); verticalLineToRelative(-3f); horizontalLineToRelative(3f)
                moveTo(11f, 5f); horizontalLineTo(5f); verticalLineToRelative(6f); horizontalLineToRelative(6f); verticalLineTo(5f); close()
                moveTo(9.5f, 14.5f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); verticalLineToRelative(-3f); horizontalLineToRelative(3f)
                moveTo(11f, 13f); horizontalLineTo(5f); verticalLineToRelative(6f); horizontalLineToRelative(6f); verticalLineTo(13f); close()
                moveTo(17.5f, 6.5f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); verticalLineToRelative(-3f); horizontalLineToRelative(3f)
                moveTo(19f, 5f); horizontalLineToRelative(-6f); verticalLineToRelative(6f); horizontalLineToRelative(6f); verticalLineTo(5f); close()
                moveTo(13f, 13f); horizontalLineToRelative(1.5f); verticalLineToRelative(1.5f); horizontalLineTo(13f); verticalLineTo(13f); close()
                moveTo(14.5f, 14.5f); horizontalLineTo(16f); verticalLineTo(16f); horizontalLineToRelative(-1.5f); verticalLineToRelative(-1.5f); close()
                moveTo(16f, 13f); horizontalLineToRelative(1.5f); verticalLineToRelative(1.5f); horizontalLineTo(16f); verticalLineTo(13f); close()
                moveTo(13f, 16f); horizontalLineToRelative(1.5f); verticalLineToRelative(1.5f); horizontalLineTo(13f); verticalLineTo(16f); close()
                moveTo(14.5f, 17.5f); horizontalLineTo(16f); verticalLineTo(19f); horizontalLineToRelative(-1.5f); verticalLineToRelative(-1.5f); close()
                moveTo(16f, 16f); horizontalLineToRelative(1.5f); verticalLineToRelative(1.5f); horizontalLineTo(16f); verticalLineTo(16f); close()
                moveTo(17.5f, 14.5f); horizontalLineTo(19f); verticalLineTo(16f); horizontalLineToRelative(-1.5f); verticalLineToRelative(-1.5f); close()
                moveTo(17.5f, 17.5f); horizontalLineTo(19f); verticalLineTo(19f); horizontalLineToRelative(-1.5f); verticalLineToRelative(-1.5f); close()
                moveTo(22f, 7f); horizontalLineToRelative(-2f); verticalLineTo(4f); horizontalLineToRelative(-3f); verticalLineTo(2f); horizontalLineToRelative(5f); verticalLineTo(7f); close()
                moveTo(22f, 22f); verticalLineToRelative(-5f); horizontalLineToRelative(-2f); verticalLineToRelative(3f); horizontalLineToRelative(-3f); verticalLineToRelative(2f); horizontalLineTo(22f); close()
                moveTo(2f, 22f); horizontalLineToRelative(5f); verticalLineToRelative(-2f); horizontalLineTo(4f); verticalLineToRelative(-3f); horizontalLineTo(2f); verticalLineTo(22f); close()
                moveTo(2f, 2f); verticalLineToRelative(5f); horizontalLineToRelative(2f); verticalLineTo(4f); horizontalLineToRelative(3f); verticalLineTo(2f); horizontalLineTo(2f); close()
            }
        }
    }

    val TableChart: ImageVector by lazy {
        materialIcon(name = "TableChart") {
            materialPath {
                moveTo(10f, 10.02f); horizontalLineToRelative(5f); verticalLineTo(21f); horizontalLineToRelative(-5f); close()
                moveTo(17f, 21f); horizontalLineToRelative(3f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineToRelative(-9f); horizontalLineToRelative(-5f); verticalLineToRelative(11f); close()
                moveTo(20f, 3f); horizontalLineTo(5f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(3f); horizontalLineToRelative(19f); verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
                moveTo(3f, 19f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(3f); verticalLineTo(10f); horizontalLineTo(3f); verticalLineToRelative(9f); close()
            }
        }
    }

    val School: ImageVector by lazy {
        materialIcon(name = "School") {
            materialPath {
                moveTo(5f, 13.18f); verticalLineToRelative(4f); lineTo(12f, 21f); lineToRelative(7f, -3.82f); verticalLineToRelative(-4f); lineTo(12f, 17f); lineToRelative(-7f, -3.82f); close()
                moveTo(12f, 3f); lineTo(1f, 9f); lineToRelative(11f, 6f); lineToRelative(9f, -4.91f); verticalLineTo(17f); horizontalLineToRelative(2f); verticalLineTo(9f); lineTo(12f, 3f); close()
            }
        }
    }

    val FileDownload: ImageVector by lazy {
        materialIcon(name = "FileDownload") {
            materialPath {
                moveTo(19f, 9f); horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineTo(9f); verticalLineToRelative(6f); horizontalLineTo(5f); lineToRelative(7f, 7f); lineToRelative(7f, -7f); close()
                moveTo(5f, 18f); verticalLineToRelative(2f); horizontalLineToRelative(14f); verticalLineToRelative(-2f); horizontalLineTo(5f); close()
            }
        }
    }

    val People: ImageVector by lazy {
        materialIcon(name = "People") {
            materialPath {
                moveTo(16f, 11f); curveToRelative(1.66f, 0f, 2.99f, -1.34f, 2.99f, -3f); reflectiveCurveTo(17.66f, 5f, 16f, 5f); curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); reflectiveCurveToRelative(1.34f, 3f, 3f, 3f); close()
                moveTo(8f, 11f); curveToRelative(1.66f, 0f, 2.99f, -1.34f, 2.99f, -3f); reflectiveCurveTo(9.66f, 5f, 8f, 5f); curveTo(6.34f, 5f, 5f, 6.34f, 5f, 8f); reflectiveCurveToRelative(1.34f, 3f, 3f, 3f); close()
                moveTo(8f, 13f); curveToRelative(-2.33f, 0f, -7f, 1.17f, -7f, 3.5f); verticalLineTo(19f); horizontalLineToRelative(14f); verticalLineToRelative(-2.5f); curveToRelative(0f, -2.33f, -4.67f, -3.5f, -7f, -3.5f); close()
                moveTo(16f, 13f); curveToRelative(-0.29f, 0f, -0.62f, 0.02f, -0.97f, 0.05f); curveToRelative(1.16f, 0.84f, 1.97f, 1.97f, 1.97f, 3.45f); verticalLineTo(19f); horizontalLineToRelative(6f); verticalLineToRelative(-2.5f); curveToRelative(0f, -2.33f, -4.67f, -3.5f, -7f, -3.5f); close()
            }
        }
    }

    val Assignment: ImageVector by lazy {
        materialIcon(name = "Assignment") {
            materialPath {
                moveTo(19f, 3f); horizontalLineToRelative(-4.18f); curveTo(14.4f, 1.84f, 13.3f, 1f, 12f, 1f); curveToRelative(-1.3f, 0f, -2.4f, 0.84f, -2.82f, 2f); horizontalLineTo(5f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(14f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(5f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
                moveTo(12f, 3f); curveToRelative(0.55f, 0f, 1f, 0.45f, 1f, 1f); reflectiveCurveToRelative(-0.45f, 1f, -1f, 1f); reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f); reflectiveCurveToRelative(0.45f, -1f, 1f, -1f); close()
                moveTo(14f, 17f); horizontalLineTo(7f); verticalLineToRelative(-2f); horizontalLineToRelative(7f); verticalLineToRelative(2f); close()
                moveTo(17f, 13f); horizontalLineTo(7f); verticalLineToRelative(-2f); horizontalLineToRelative(10f); verticalLineToRelative(2f); close()
                moveTo(17f, 9f); horizontalLineTo(7f); verticalLineTo(7f); horizontalLineToRelative(10f); verticalLineToRelative(2f); close()
            }
        }
    }

    val PersonAdd: ImageVector by lazy {
        materialIcon(name = "PersonAdd") {
            materialPath {
                moveTo(15f, 12f); curveToRelative(2.21f, 0f, 4f, -1.79f, 4f, -4f); reflectiveCurveToRelative(-1.79f, -4f, -4f, -4f); reflectiveCurveToRelative(-4f, 1.79f, -4f, 4f); reflectiveCurveToRelative(1.79f, 4f, 4f, 4f); close()
                moveTo(6f, 10f); verticalLineTo(7f); horizontalLineTo(4f); verticalLineToRelative(3f); horizontalLineTo(1f); verticalLineToRelative(2f); horizontalLineToRelative(3f); verticalLineToRelative(3f); horizontalLineToRelative(2f); verticalLineToRelative(-3f); horizontalLineToRelative(3f); verticalLineToRelative(-2f); horizontalLineTo(6f); close()
                moveTo(15f, 14f); curveToRelative(-2.67f, 0f, -8f, 1.34f, -8f, 4f); verticalLineToRelative(2f); horizontalLineToRelative(16f); verticalLineToRelative(-2f); curveToRelative(0f, -2.66f, -5.33f, -4f, -8f, -4f); close()
            }
        }
    }

    val UploadFile: ImageVector by lazy {
        materialIcon(name = "UploadFile") {
            materialPath {
                moveTo(14f, 2f); horizontalLineTo(6f); curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f); lineTo(4f, 20f); curveToRelative(0f, 1.1f, 0.89f, 2f, 1.99f, 2f); horizontalLineTo(18f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f); lineToRelative(-6f, -6f); close()
                moveTo(13f, 9f); verticalLineTo(3.5f); lineTo(18.5f, 9f); horizontalLineTo(13f); close()
                moveTo(13f, 19f); horizontalLineToRelative(-2f); verticalLineToRelative(-4f); horizontalLineTo(8f); lineToRelative(4f, -4f); lineToRelative(4f, 4f); horizontalLineToRelative(-3f); verticalLineToRelative(4f); close()
            }
        }
    }

    val ContentPaste: ImageVector by lazy {
        materialIcon(name = "ContentPaste") {
            materialPath {
                moveTo(19f, 2f); horizontalLineToRelative(-4.18f); curveTo(14.4f, 0.84f, 13.3f, 0f, 12f, 0f); curveToRelative(-1.3f, 0f, -2.4f, 0.84f, -2.82f, 2f); horizontalLineTo(5f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(16f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(4f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); close()
                moveTo(12f, 2f); curveToRelative(0.55f, 0f, 1f, 0.45f, 1f, 1f); reflectiveCurveToRelative(-0.45f, 1f, -1f, 1f); reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f); reflectiveCurveToRelative(0.45f, -1f, 1f, -1f); close()
                moveTo(19f, 20f); horizontalLineTo(5f); verticalLineTo(4f); horizontalLineToRelative(2f); verticalLineToRelative(3f); horizontalLineToRelative(10f); verticalLineTo(4f); horizontalLineToRelative(2f); verticalLineToRelative(16f); close()
            }
        }
    }

    val Print: ImageVector by lazy {
        materialIcon(name = "Print") {
            materialPath {
                moveTo(19f, 8f); horizontalLineTo(5f); curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f); verticalLineToRelative(6f); horizontalLineToRelative(4f); verticalLineToRelative(4f); horizontalLineToRelative(12f); verticalLineToRelative(-4f); horizontalLineToRelative(4f); verticalLineToRelative(-6f); curveToRelative(0f, -1.66f, -1.34f, -3f, -3f, -3f); close()
                moveTo(16f, 19f); horizontalLineTo(8f); verticalLineToRelative(-5f); horizontalLineToRelative(8f); verticalLineToRelative(5f); close()
                moveTo(19f, 12f); curveToRelative(-0.55f, 0f, -1f, -0.45f, -1f, -1f); reflectiveCurveToRelative(0.45f, -1f, 1f, -1f); reflectiveCurveToRelative(1f, 0.45f, 1f, 1f); reflectiveCurveToRelative(-0.45f, 1f, -1f, 1f); close()
                moveTo(18f, 3f); horizontalLineTo(6f); verticalLineToRelative(4f); horizontalLineToRelative(12f); verticalLineTo(3f); close()
            }
        }
    }

    val PhotoLibrary: ImageVector by lazy {
        materialIcon(name = "PhotoLibrary") {
            materialPath {
                moveTo(22f, 16f); verticalLineTo(4f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); horizontalLineTo(8f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(12f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); close()
                moveTo(11f, 12f); lineToRelative(2.03f, 2.71f); lineTo(16f, 11f); lineToRelative(4f, 5f); horizontalLineTo(8f); lineToRelative(3f, -4f); close()
                moveTo(2f, 6f); verticalLineToRelative(14f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(14f); verticalLineToRelative(-2f); horizontalLineTo(4f); verticalLineTo(6f); horizontalLineTo(2f); close()
            }
        }
    }

    val CameraAlt: ImageVector by lazy {
        materialIcon(name = "CameraAlt") {
            materialPath {
                moveTo(12f, 15.2f); curveToRelative(1.77f, 0f, 3.2f, -1.43f, 3.2f, -3.2f); reflectiveCurveTo(13.77f, 8.8f, 12f, 8.8f); reflectiveCurveTo(8.8f, 10.23f, 8.8f, 12f); reflectiveCurveToRelative(1.43f, 3.2f, 3.2f, 3.2f); close()
                moveTo(9f, 2f); lineTo(7.17f, 4f); horizontalLineTo(4f); curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f); verticalLineToRelative(12f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(16f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(6f); curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f); horizontalLineToRelative(-3.17f); lineTo(15f, 2f); horizontalLineTo(9f); close()
                moveTo(12f, 17f); curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f); reflectiveCurveToRelative(2.24f, -5f, 5f, -5f); reflectiveCurveToRelative(5f, 2.24f, 5f, 5f); reflectiveCurveToRelative(-2.24f, 5f, -5f, 5f); close()
            }
        }
    }

    val FlashOn: ImageVector by lazy {
        materialIcon(name = "FlashOn") {
            materialPath {
                moveTo(7f, 2f); verticalLineToRelative(11f); horizontalLineToRelative(3f); verticalLineToRelative(9f); lineToRelative(7f, -12f); horizontalLineToRelative(-4f); lineToRelative(4f, -8f); close()
            }
        }
    }

    val FlashOff: ImageVector by lazy {
        materialIcon(name = "FlashOff") {
            materialPath {
                moveTo(3.27f, 3f); lineTo(2f, 4.27f); lineToRelative(5f, 5f); verticalLineTo(13f); horizontalLineToRelative(3f); verticalLineToRelative(9f); lineToRelative(3.58f, -6.14f); lineTo(17.73f, 20f); lineTo(19f, 18.73f); lineTo(3.27f, 3f); close()
                moveTo(17f, 10f); horizontalLineToRelative(-4f); lineToRelative(4f, -8f); horizontalLineTo(7f); verticalLineToRelative(2.18f); lineToRelative(8.46f, 8.46f); lineTo(17f, 10f); close()
            }
        }
    }

    val Description: ImageVector by lazy {
        materialIcon(name = "Description") {
            materialPath {
                moveTo(14f, 2f); horizontalLineTo(6f); curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f); lineTo(4f, 20f); curveToRelative(0f, 1.1f, 0.89f, 2f, 1.99f, 2f); horizontalLineTo(18f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(8f); lineToRelative(-6f, -6f); close()
                moveTo(16f, 18f); horizontalLineTo(8f); verticalLineToRelative(-2f); horizontalLineToRelative(8f); verticalLineToRelative(2f); close()
                moveTo(16f, 14f); horizontalLineTo(8f); verticalLineToRelative(-2f); horizontalLineToRelative(8f); verticalLineToRelative(2f); close()
                moveTo(13f, 9f); verticalLineTo(3.5f); lineTo(18.5f, 9f); horizontalLineTo(13f); close()
            }
        }
    }

    val Upload: ImageVector by lazy {
        materialIcon(name = "Upload") {
            materialPath {
                moveTo(9f, 16f); horizontalLineToRelative(6f); verticalLineToRelative(-6f); horizontalLineToRelative(4f); lineToRelative(-7f, -7f); lineToRelative(-7f, 7f); horizontalLineToRelative(4f); verticalLineToRelative(6f); close()
                moveTo(5f, 18f); horizontalLineToRelative(14f); verticalLineToRelative(2f); horizontalLineTo(5f); verticalLineToRelative(-2f); close()
            }
        }
    }

    val Download: ImageVector by lazy {
        materialIcon(name = "Download") {
            materialPath {
                moveTo(5f, 20f); horizontalLineToRelative(14f); verticalLineToRelative(-2f); horizontalLineTo(5f); verticalLineToRelative(2f); close()
                moveTo(19f, 9f); horizontalLineToRelative(-4f); verticalLineTo(3f); horizontalLineTo(9f); verticalLineToRelative(6f); horizontalLineTo(5f); lineToRelative(7f, 7f); lineToRelative(7f, -7f); close()
            }
        }
    }

    val DeleteForever: ImageVector by lazy {
        materialIcon(name = "DeleteForever") {
            materialPath {
                moveTo(6f, 19f); curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f); horizontalLineToRelative(8f); curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f); verticalLineTo(7f); horizontalLineTo(6f); verticalLineToRelative(12f); close()
                moveTo(8.46f, 11.88f); lineToRelative(1.41f, -1.41f); lineTo(12f, 12.59f); lineToRelative(2.12f, -2.12f); lineToRelative(1.41f, 1.41f); lineTo(13.41f, 14f); lineToRelative(2.12f, 2.12f); lineToRelative(-1.41f, 1.41f); lineTo(12f, 15.41f); lineToRelative(-2.12f, 2.12f); lineToRelative(-1.41f, -1.41f); lineTo(10.59f, 14f); lineToRelative(-2.13f, -2.12f); close()
                moveTo(15.5f, 4f); lineToRelative(-1f, -1f); horizontalLineToRelative(-5f); lineToRelative(-1f, 1f); horizontalLineTo(5f); verticalLineToRelative(2f); horizontalLineToRelative(14f); verticalLineTo(4f); close()
            }
        }
    }
}
