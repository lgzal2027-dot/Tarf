package com.example.ui.theme

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Lightweight Material vector icons replacing the 35MB material-icons-extended artifact
 * so release R8 minification stays fast and reliable during Play Store publishing.
 */
object AppIcons {

  val AddAPhoto: ImageVector by lazy {
    materialIcon(name = "Filled.AddAPhoto") {
      materialPath {
        moveTo(3.0f, 4.0f)
        verticalLineTo(1.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(3.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(2.0f)
        horizontalLineTo(5.0f)
        verticalLineToRelative(3.0f)
        horizontalLineTo(3.0f)
        verticalLineTo(6.0f)
        horizontalLineTo(0.0f)
        verticalLineTo(4.0f)
        horizontalLineToRelative(3.0f)
        close()
        moveTo(6.0f, 10.0f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(3.0f)
        verticalLineTo(4.0f)
        horizontalLineToRelative(7.0f)
        lineToRelative(1.83f, 2.0f)
        horizontalLineTo(21.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, 0.9f, 2.0f, 2.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, -0.9f, 2.0f, -2.0f, 2.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, -0.9f, -2.0f, -2.0f)
        verticalLineTo(10.0f)
        horizontalLineToRelative(3.0f)
        close()
        moveTo(13.0f, 19.0f)
        curveToRelative(2.76f, 0.0f, 5.0f, -2.24f, 5.0f, -5.0f)
        reflectiveCurveToRelative(-2.24f, -5.0f, -5.0f, -5.0f)
        reflectiveCurveToRelative(-5.0f, 2.24f, -5.0f, 5.0f)
        reflectiveCurveToRelative(2.24f, 5.0f, 5.0f, 5.0f)
        close()
        moveTo(9.8f, 14.0f)
        curveToRelative(0.0f, 1.77f, 1.43f, 3.2f, 3.2f, 3.2f)
        reflectiveCurveToRelative(3.2f, -1.43f, 3.2f, -3.2f)
        reflectiveCurveToRelative(-1.43f, -3.2f, -3.2f, -3.2f)
        reflectiveCurveToRelative(-3.2f, 1.43f, -3.2f, 3.2f)
        close()
      }
    }
  }

  val AddPhotoAlternate: ImageVector by lazy {
    materialIcon(name = "Filled.AddPhotoAlternate") {
      materialPath {
        moveTo(19.0f, 7.0f)
        verticalLineToRelative(2.99f)
        reflectiveCurveToRelative(-1.99f, 0.01f, -2.0f, 0.0f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(-3.0f)
        reflectiveCurveToRelative(0.01f, -1.99f, 0.0f, -2.0f)
        horizontalLineToRelative(3.0f)
        verticalLineTo(2.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(3.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(-3.0f)
        close()
        moveTo(16.0f, 11.0f)
        verticalLineTo(8.0f)
        horizontalLineToRelative(-3.0f)
        verticalLineTo(5.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(12.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(12.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-8.0f)
        horizontalLineToRelative(-3.0f)
        close()
        moveTo(5.0f, 19.0f)
        lineToRelative(3.0f, -4.0f)
        lineToRelative(2.0f, 3.0f)
        lineToRelative(3.0f, -4.0f)
        lineToRelative(4.0f, 5.0f)
        horizontalLineTo(5.0f)
        close()
      }
    }
  }

  val AdminPanelSettings: ImageVector by lazy {
    materialIcon(name = "Filled.AdminPanelSettings") {
      materialPath {
        moveTo(17.0f, 11.0f)
        curveToRelative(0.34f, 0.0f, 0.67f, 0.04f, 1.0f, 0.09f)
        verticalLineTo(6.27f)
        lineTo(10.5f, 3.0f)
        lineTo(3.0f, 6.27f)
        verticalLineToRelative(4.91f)
        curveToRelative(0.0f, 4.54f, 3.2f, 8.79f, 7.5f, 9.82f)
        curveToRelative(0.55f, -0.13f, 1.08f, -0.32f, 1.6f, -0.55f)
        curveToRelative(-0.69f, -0.98f, -1.1f, -2.17f, -1.1f, -3.45f)
        curveToRelative(0.0f, -3.31f, 2.69f, -6.0f, 6.0f, -6.0f)
        close()
        moveTo(17.0f, 13.0f)
        curveToRelative(-2.21f, 0.0f, -4.0f, 1.79f, -4.0f, 4.0f)
        reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
        reflectiveCurveToRelative(4.0f, -1.79f, 4.0f, -4.0f)
        reflectiveCurveToRelative(-1.79f, -4.0f, -4.0f, -4.0f)
        close()
        moveTo(17.0f, 14.38f)
        curveToRelative(0.62f, 0.0f, 1.12f, 0.51f, 1.12f, 1.12f)
        reflectiveCurveToRelative(-0.51f, 1.12f, -1.12f, 1.12f)
        reflectiveCurveToRelative(-1.12f, -0.51f, -1.12f, -1.12f)
        reflectiveCurveToRelative(0.5f, -1.12f, 1.12f, -1.12f)
        close()
        moveTo(17.0f, 19.75f)
        curveToRelative(-0.93f, 0.0f, -1.74f, -0.46f, -2.24f, -1.17f)
        curveToRelative(0.05f, -0.72f, 1.51f, -1.08f, 2.24f, -1.08f)
        reflectiveCurveToRelative(2.19f, 0.36f, 2.24f, 1.08f)
        curveToRelative(-0.5f, 0.71f, -1.31f, 1.17f, -2.24f, 1.17f)
        close()
      }
    }
  }

  val AutoAwesome: ImageVector by lazy {
    materialIcon(name = "Filled.AutoAwesome") {
      materialPath {
        moveTo(19.0f, 9.0f)
        lineToRelative(1.25f, -2.75f)
        lineTo(23.0f, 5.0f)
        lineToRelative(-2.75f, -1.25f)
        lineTo(19.0f, 1.0f)
        lineToRelative(-1.25f, 2.75f)
        lineTo(15.0f, 5.0f)
        lineToRelative(2.75f, 1.25f)
        lineTo(19.0f, 9.0f)
        close()
        moveTo(11.5f, 9.5f)
        lineTo(9.0f, 4.0f)
        lineTo(6.5f, 9.5f)
        lineTo(1.0f, 12.0f)
        lineToRelative(5.5f, 2.5f)
        lineTo(9.0f, 20.0f)
        lineToRelative(2.5f, -5.5f)
        lineTo(17.0f, 12.0f)
        lineToRelative(-5.5f, -2.5f)
        close()
        moveTo(19.0f, 15.0f)
        lineToRelative(-1.25f, 2.75f)
        lineTo(15.0f, 19.0f)
        lineToRelative(2.75f, 1.25f)
        lineTo(19.0f, 23.0f)
        lineToRelative(1.25f, -2.75f)
        lineTo(23.0f, 19.0f)
        lineToRelative(-2.75f, -1.25f)
        lineTo(19.0f, 15.0f)
        close()
      }
    }
  }

  val Chat: ImageVector by lazy {
    materialIcon(name = "AutoMirrored.Filled.Chat", autoMirror = true) {
      materialPath {
        moveTo(20.0f, 2.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-1.1f, 0.0f, -1.99f, 0.9f, -1.99f, 2.0f)
        lineTo(2.0f, 22.0f)
        lineToRelative(4.0f, -4.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(4.0f)
        curveToRelative(0.0f, -1.1f, -0.9f, -2.0f, -2.0f, -2.0f)
        close()
        moveTo(6.0f, 9.0f)
        horizontalLineToRelative(12.0f)
        verticalLineToRelative(2.0f)
        horizontalLineTo(6.0f)
        verticalLineTo(9.0f)
        close()
        moveTo(14.0f, 14.0f)
        horizontalLineTo(6.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(18.0f, 8.0f)
        horizontalLineTo(6.0f)
        verticalLineTo(6.0f)
        horizontalLineToRelative(12.0f)
        verticalLineToRelative(2.0f)
        close()
      }
    }
  }

  val CloudOff: ImageVector by lazy {
    materialIcon(name = "Filled.CloudOff") {
      materialPath {
        moveTo(19.35f, 10.04f)
        curveTo(18.67f, 6.59f, 15.64f, 4.0f, 12.0f, 4.0f)
        curveToRelative(-1.48f, 0.0f, -2.85f, 0.43f, -4.01f, 1.17f)
        lineToRelative(1.46f, 1.46f)
        curveTo(10.21f, 6.23f, 11.08f, 6.0f, 12.0f, 6.0f)
        curveToRelative(3.04f, 0.0f, 5.5f, 2.46f, 5.5f, 5.5f)
        verticalLineToRelative(0.5f)
        horizontalLineTo(19.0f)
        curveToRelative(1.66f, 0.0f, 3.0f, 1.34f, 3.0f, 3.0f)
        curveToRelative(0.0f, 1.13f, -0.64f, 2.11f, -1.56f, 2.62f)
        lineToRelative(1.45f, 1.45f)
        curveTo(23.16f, 18.16f, 24.0f, 16.68f, 24.0f, 15.0f)
        curveToRelative(0.0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f)
        close()
        moveTo(3.0f, 5.27f)
        lineToRelative(2.75f, 2.74f)
        curveTo(2.56f, 8.15f, 0.0f, 10.77f, 0.0f, 14.0f)
        curveToRelative(0.0f, 3.31f, 2.69f, 6.0f, 6.0f, 6.0f)
        horizontalLineToRelative(11.73f)
        lineToRelative(2.0f, 2.0f)
        lineTo(21.0f, 20.73f)
        lineTo(4.27f, 4.0f)
        lineTo(3.0f, 5.27f)
        close()
        moveTo(7.73f, 10.0f)
        lineToRelative(8.0f, 8.0f)
        horizontalLineTo(6.0f)
        curveToRelative(-2.21f, 0.0f, -4.0f, -1.79f, -4.0f, -4.0f)
        reflectiveCurveToRelative(1.79f, -4.0f, 4.0f, -4.0f)
        horizontalLineToRelative(1.73f)
        close()
      }
    }
  }

  val DeleteOutline: ImageVector by lazy {
    materialIcon(name = "Filled.DeleteOutline") {
      materialPath {
        moveTo(6.0f, 19.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(8.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(7.0f)
        horizontalLineTo(6.0f)
        verticalLineToRelative(12.0f)
        close()
        moveTo(8.0f, 9.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(10.0f)
        horizontalLineTo(8.0f)
        verticalLineTo(9.0f)
        close()
        moveTo(15.5f, 4.0f)
        lineToRelative(-1.0f, -1.0f)
        horizontalLineToRelative(-5.0f)
        lineToRelative(-1.0f, 1.0f)
        horizontalLineTo(5.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(14.0f)
        verticalLineTo(4.0f)
        close()
      }
    }
  }

  val FlashOn: ImageVector by lazy {
    materialIcon(name = "Filled.FlashOn") {
      materialPath {
        moveTo(7.0f, 2.0f)
        verticalLineToRelative(11.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(9.0f)
        lineToRelative(7.0f, -12.0f)
        horizontalLineToRelative(-4.0f)
        lineToRelative(4.0f, -8.0f)
        close()
      }
    }
  }

  val Language: ImageVector by lazy {
    materialIcon(name = "Filled.Language") {
      materialPath {
        moveTo(11.99f, 2.0f)
        curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
        curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
        reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
        close()
        moveTo(18.92f, 8.0f)
        horizontalLineToRelative(-2.95f)
        curveToRelative(-0.32f, -1.25f, -0.78f, -2.45f, -1.38f, -3.56f)
        curveToRelative(1.84f, 0.63f, 3.37f, 1.91f, 4.33f, 3.56f)
        close()
        moveTo(12.0f, 4.04f)
        curveToRelative(0.83f, 1.2f, 1.48f, 2.53f, 1.91f, 3.96f)
        horizontalLineToRelative(-3.82f)
        curveToRelative(0.43f, -1.43f, 1.08f, -2.76f, 1.91f, -3.96f)
        close()
        moveTo(4.26f, 14.0f)
        curveTo(4.1f, 13.36f, 4.0f, 12.69f, 4.0f, 12.0f)
        reflectiveCurveToRelative(0.1f, -1.36f, 0.26f, -2.0f)
        horizontalLineToRelative(3.38f)
        curveToRelative(-0.08f, 0.66f, -0.14f, 1.32f, -0.14f, 2.0f)
        curveToRelative(0.0f, 0.68f, 0.06f, 1.34f, 0.14f, 2.0f)
        horizontalLineTo(4.26f)
        close()
        moveTo(5.08f, 16.0f)
        horizontalLineToRelative(2.95f)
        curveToRelative(0.32f, 1.25f, 0.78f, 2.45f, 1.38f, 3.56f)
        curveToRelative(-1.84f, -0.63f, -3.37f, -1.9f, -4.33f, -3.56f)
        close()
        moveTo(8.03f, 8.0f)
        horizontalLineTo(5.08f)
        curveToRelative(0.96f, -1.66f, 2.49f, -2.93f, 4.33f, -3.56f)
        curveTo(8.81f, 5.55f, 8.35f, 6.75f, 8.03f, 8.0f)
        close()
        moveTo(12.0f, 19.96f)
        curveToRelative(-0.83f, -1.2f, -1.48f, -2.53f, -1.91f, -3.96f)
        horizontalLineToRelative(3.82f)
        curveToRelative(-0.43f, 1.43f, -1.08f, 2.76f, -1.91f, 3.96f)
        close()
        moveTo(14.34f, 14.0f)
        horizontalLineTo(9.66f)
        curveToRelative(-0.09f, -0.66f, -0.16f, -1.32f, -0.16f, -2.0f)
        curveToRelative(0.0f, -0.68f, 0.07f, -1.35f, 0.16f, -2.0f)
        horizontalLineToRelative(4.68f)
        curveToRelative(0.09f, 0.65f, 0.16f, 1.32f, 0.16f, 2.0f)
        curveToRelative(0.0f, 0.68f, -0.07f, 1.34f, -0.16f, 2.0f)
        close()
        moveTo(14.59f, 19.56f)
        curveToRelative(0.6f, -1.11f, 1.06f, -2.31f, 1.38f, -3.56f)
        horizontalLineToRelative(2.95f)
        curveToRelative(-0.96f, 1.65f, -2.49f, 2.93f, -4.33f, 3.56f)
        close()
        moveTo(16.36f, 14.0f)
        curveToRelative(0.08f, -0.66f, 0.14f, -1.32f, 0.14f, -2.0f)
        curveToRelative(0.0f, -0.68f, -0.06f, -1.34f, -0.14f, -2.0f)
        horizontalLineToRelative(3.38f)
        curveToRelative(0.16f, 0.64f, 0.26f, 1.31f, 0.26f, 2.0f)
        reflectiveCurveToRelative(-0.1f, 1.36f, -0.26f, 2.0f)
        horizontalLineToRelative(-3.38f)
        close()
      }
    }
  }

  val Link: ImageVector by lazy {
    materialIcon(name = "Filled.Link") {
      materialPath {
        moveTo(3.9f, 12.0f)
        curveToRelative(0.0f, -1.71f, 1.39f, -3.1f, 3.1f, -3.1f)
        horizontalLineToRelative(4.0f)
        verticalLineTo(7.0f)
        horizontalLineTo(7.0f)
        curveToRelative(-2.76f, 0.0f, -5.0f, 2.24f, -5.0f, 5.0f)
        reflectiveCurveToRelative(2.24f, 5.0f, 5.0f, 5.0f)
        horizontalLineToRelative(4.0f)
        verticalLineToRelative(-1.9f)
        horizontalLineTo(7.0f)
        curveToRelative(-1.71f, 0.0f, -3.1f, -1.39f, -3.1f, -3.1f)
        close()
        moveTo(8.0f, 13.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineTo(8.0f)
        verticalLineToRelative(2.0f)
        close()
        moveTo(17.0f, 7.0f)
        horizontalLineToRelative(-4.0f)
        verticalLineToRelative(1.9f)
        horizontalLineToRelative(4.0f)
        curveToRelative(1.71f, 0.0f, 3.1f, 1.39f, 3.1f, 3.1f)
        reflectiveCurveToRelative(-1.39f, 3.1f, -3.1f, 3.1f)
        horizontalLineToRelative(-4.0f)
        verticalLineTo(17.0f)
        horizontalLineToRelative(4.0f)
        curveToRelative(2.76f, 0.0f, 5.0f, -2.24f, 5.0f, -5.0f)
        reflectiveCurveToRelative(-2.24f, -5.0f, -5.0f, -5.0f)
        close()
      }
    }
  }

  val Logout: ImageVector by lazy {
    materialIcon(name = "AutoMirrored.Filled.Logout", autoMirror = true) {
      materialPath {
        moveTo(17.0f, 7.0f)
        lineToRelative(-1.41f, 1.41f)
        lineTo(18.17f, 11.0f)
        horizontalLineTo(8.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(10.17f)
        lineToRelative(-2.58f, 2.58f)
        lineTo(17.0f, 17.0f)
        lineToRelative(5.0f, -5.0f)
        close()
        moveTo(4.0f, 5.0f)
        horizontalLineToRelative(8.0f)
        verticalLineTo(3.0f)
        horizontalLineTo(4.0f)
        curveToRelative(-1.1f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineTo(4.0f)
        verticalLineTo(5.0f)
        close()
      }
    }
  }

  val OpenInNew: ImageVector by lazy {
    materialIcon(name = "AutoMirrored.Filled.OpenInNew", autoMirror = true) {
      materialPath {
        moveTo(19.0f, 19.0f)
        horizontalLineTo(5.0f)
        verticalLineTo(5.0f)
        horizontalLineToRelative(7.0f)
        verticalLineTo(3.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-7.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(7.0f)
        close()
        moveTo(14.0f, 3.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(3.59f)
        lineToRelative(-9.83f, 9.83f)
        lineToRelative(1.41f, 1.41f)
        lineTo(19.0f, 6.41f)
        verticalLineTo(10.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(3.0f)
        horizontalLineToRelative(-7.0f)
        close()
      }
    }
  }

  val PersonAddAlt1: ImageVector by lazy {
    materialIcon(name = "Filled.PersonAddAlt1") {
      materialPath {
        moveTo(13.0f, 8.0f)
        curveToRelative(0.0f, -2.21f, -1.79f, -4.0f, -4.0f, -4.0f)
        reflectiveCurveTo(5.0f, 5.79f, 5.0f, 8.0f)
        reflectiveCurveToRelative(1.79f, 4.0f, 4.0f, 4.0f)
        reflectiveCurveTo(13.0f, 10.21f, 13.0f, 8.0f)
        close()
        moveTo(15.0f, 10.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(3.0f)
        horizontalLineToRelative(2.0f)
        verticalLineToRelative(-3.0f)
        horizontalLineToRelative(3.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-3.0f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(3.0f)
        horizontalLineTo(15.0f)
        close()
        moveTo(1.0f, 18.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(16.0f)
        verticalLineToRelative(-2.0f)
        curveToRelative(0.0f, -2.66f, -5.33f, -4.0f, -8.0f, -4.0f)
        reflectiveCurveTo(1.0f, 15.34f, 1.0f, 18.0f)
        close()
      }
    }
  }

  val Public: ImageVector by lazy {
    materialIcon(name = "Filled.Public") {
      materialPath {
        moveTo(12.0f, 2.0f)
        curveTo(6.48f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.48f, 10.0f, 10.0f, 10.0f)
        reflectiveCurveToRelative(10.0f, -4.48f, 10.0f, -10.0f)
        reflectiveCurveTo(17.52f, 2.0f, 12.0f, 2.0f)
        close()
        moveTo(11.0f, 19.93f)
        curveToRelative(-3.95f, -0.49f, -7.0f, -3.85f, -7.0f, -7.93f)
        curveToRelative(0.0f, -0.62f, 0.08f, -1.21f, 0.21f, -1.79f)
        lineTo(9.0f, 15.0f)
        verticalLineToRelative(1.0f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        verticalLineToRelative(1.93f)
        close()
        moveTo(17.9f, 17.39f)
        curveToRelative(-0.26f, -0.81f, -1.0f, -1.39f, -1.9f, -1.39f)
        horizontalLineToRelative(-1.0f)
        verticalLineToRelative(-3.0f)
        curveToRelative(0.0f, -0.55f, -0.45f, -1.0f, -1.0f, -1.0f)
        horizontalLineTo(8.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(0.55f, 0.0f, 1.0f, -0.45f, 1.0f, -1.0f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(2.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineToRelative(-0.41f)
        curveToRelative(2.93f, 1.19f, 5.0f, 4.06f, 5.0f, 7.41f)
        curveToRelative(0.0f, 2.08f, -0.8f, 3.97f, -2.1f, 5.39f)
        close()
      }
    }
  }

  val Publish: ImageVector by lazy {
    materialIcon(name = "Filled.Publish") {
      materialPath {
        moveTo(5.0f, 4.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(14.0f)
        verticalLineTo(4.0f)
        horizontalLineTo(5.0f)
        close()
        moveTo(5.0f, 14.0f)
        horizontalLineToRelative(4.0f)
        verticalLineToRelative(6.0f)
        horizontalLineToRelative(6.0f)
        verticalLineToRelative(-6.0f)
        horizontalLineToRelative(4.0f)
        lineToRelative(-7.0f, -7.0f)
        lineToRelative(-7.0f, 7.0f)
        close()
      }
    }
  }

  val Restore: ImageVector by lazy {
    materialIcon(name = "Filled.Restore") {
      materialPath {
        moveTo(13.0f, 3.0f)
        curveToRelative(-4.97f, 0.0f, -9.0f, 4.03f, -9.0f, 9.0f)
        horizontalLineTo(1.0f)
        lineToRelative(3.89f, 3.89f)
        lineToRelative(0.07f, 0.14f)
        lineTo(9.0f, 12.0f)
        horizontalLineTo(6.0f)
        curveToRelative(0.0f, -3.87f, 3.13f, -7.0f, 7.0f, -7.0f)
        reflectiveCurveToRelative(7.0f, 3.13f, 7.0f, 7.0f)
        reflectiveCurveToRelative(-3.13f, 7.0f, -7.0f, 7.0f)
        curveToRelative(-1.93f, 0.0f, -3.68f, -0.79f, -4.94f, -2.06f)
        lineToRelative(-1.42f, 1.42f)
        curveTo(8.27f, 19.99f, 10.51f, 21.0f, 13.0f, 21.0f)
        curveToRelative(4.97f, 0.0f, 9.0f, -4.03f, 9.0f, -9.0f)
        reflectiveCurveToRelative(-4.03f, -9.0f, -9.0f, -9.0f)
        close()
        moveTo(12.0f, 8.0f)
        verticalLineToRelative(5.0f)
        lineToRelative(4.28f, 2.54f)
        lineToRelative(0.72f, -1.21f)
        lineToRelative(-3.5f, -2.08f)
        verticalLineTo(8.0f)
        horizontalLineTo(12.0f)
        close()
      }
    }
  }

  val Save: ImageVector by lazy {
    materialIcon(name = "Filled.Save") {
      materialPath {
        moveTo(17.0f, 3.0f)
        horizontalLineTo(5.0f)
        curveToRelative(-1.11f, 0.0f, -2.0f, 0.9f, -2.0f, 2.0f)
        verticalLineToRelative(14.0f)
        curveToRelative(0.0f, 1.1f, 0.89f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(14.0f)
        curveToRelative(1.1f, 0.0f, 2.0f, -0.9f, 2.0f, -2.0f)
        verticalLineTo(7.0f)
        lineToRelative(-4.0f, -4.0f)
        close()
        moveTo(12.0f, 19.0f)
        curveToRelative(-1.66f, 0.0f, -3.0f, -1.34f, -3.0f, -3.0f)
        reflectiveCurveToRelative(1.34f, -3.0f, 3.0f, -3.0f)
        reflectiveCurveToRelative(3.0f, 1.34f, 3.0f, 3.0f)
        reflectiveCurveToRelative(-1.34f, 3.0f, -3.0f, 3.0f)
        close()
        moveTo(15.0f, 9.0f)
        horizontalLineTo(5.0f)
        verticalLineTo(5.0f)
        horizontalLineToRelative(10.0f)
        verticalLineToRelative(4.0f)
        close()
      }
    }
  }

  val Schedule: ImageVector by lazy {
    materialIcon(name = "Filled.Schedule") {
      materialPath {
        moveTo(11.99f, 2.0f)
        curveTo(6.47f, 2.0f, 2.0f, 6.48f, 2.0f, 12.0f)
        reflectiveCurveToRelative(4.47f, 10.0f, 9.99f, 10.0f)
        curveTo(17.52f, 22.0f, 22.0f, 17.52f, 22.0f, 12.0f)
        reflectiveCurveTo(17.52f, 2.0f, 11.99f, 2.0f)
        close()
        moveTo(12.0f, 20.0f)
        curveToRelative(-4.42f, 0.0f, -8.0f, -3.58f, -8.0f, -8.0f)
        reflectiveCurveToRelative(3.58f, -8.0f, 8.0f, -8.0f)
        reflectiveCurveToRelative(8.0f, 3.58f, 8.0f, 8.0f)
        reflectiveCurveToRelative(-3.58f, 8.0f, -8.0f, 8.0f)
        close()
        moveTo(12.5f, 7.0f)
        horizontalLineTo(11.0f)
        verticalLineToRelative(6.0f)
        lineToRelative(5.25f, 3.15f)
        lineToRelative(0.75f, -1.23f)
        lineToRelative(-4.5f, -2.67f)
        close()
      }
    }
  }

  val SearchOff: ImageVector by lazy {
    materialIcon(name = "Filled.SearchOff") {
      materialPath {
        moveTo(15.5f, 14.0f)
        horizontalLineToRelative(-0.79f)
        lineToRelative(-0.28f, -0.27f)
        curveTo(15.41f, 12.59f, 16.0f, 11.11f, 16.0f, 9.5f)
        curveTo(16.0f, 5.91f, 13.09f, 3.0f, 9.5f, 3.0f)
        curveTo(6.08f, 3.0f, 3.28f, 5.64f, 3.03f, 9.0f)
        horizontalLineToRelative(2.02f)
        curveTo(5.3f, 6.75f, 7.18f, 5.0f, 9.5f, 5.0f)
        curveTo(11.99f, 5.0f, 14.0f, 7.01f, 14.0f, 9.5f)
        reflectiveCurveTo(11.99f, 14.0f, 9.5f, 14.0f)
        curveToRelative(-0.17f, 0.0f, -0.33f, -0.03f, -0.5f, -0.05f)
        verticalLineToRelative(2.02f)
        curveTo(9.17f, 15.99f, 9.33f, 16.0f, 9.5f, 16.0f)
        curveToRelative(1.61f, 0.0f, 3.09f, -0.59f, 4.23f, -1.57f)
        lineToRelative(0.27f, 0.28f)
        verticalLineToRelative(0.79f)
        lineToRelative(5.0f, 4.99f)
        lineTo(20.49f, 19.0f)
        lineTo(15.5f, 14.0f)
        close()
        moveTo(6.47f, 10.82f)
        lineTo(4.0f, 13.29f)
        lineToRelative(-2.47f, -2.47f)
        lineToRelative(-0.71f, 0.71f)
        lineTo(3.29f, 14.0f)
        lineTo(0.82f, 16.47f)
        lineToRelative(0.71f, 0.71f)
        lineTo(4.0f, 14.71f)
        lineToRelative(2.47f, 2.47f)
        lineToRelative(0.71f, -0.71f)
        lineTo(4.71f, 14.0f)
        lineToRelative(2.47f, -2.47f)
        close()
      }
    }
  }

  val Style: ImageVector by lazy {
    materialIcon(name = "Filled.Style") {
      materialPath {
        moveTo(2.53f, 19.65f)
        lineToRelative(1.34f, 0.56f)
        verticalLineToRelative(-9.03f)
        lineToRelative(-2.43f, 5.86f)
        curveToRelative(-0.41f, 1.02f, 0.08f, 2.19f, 1.09f, 2.61f)
        close()
        moveTo(22.03f, 15.95f)
        lineTo(17.07f, 3.98f)
        curveToRelative(-0.31f, -0.75f, -1.04f, -1.21f, -1.81f, -1.23f)
        curveToRelative(-0.26f, 0.0f, -0.53f, 0.04f, -0.79f, 0.15f)
        lineTo(7.1f, 5.95f)
        curveToRelative(-0.75f, 0.31f, -1.21f, 1.03f, -1.23f, 1.8f)
        curveToRelative(-0.01f, 0.27f, 0.04f, 0.54f, 0.15f, 0.8f)
        lineToRelative(4.96f, 11.97f)
        curveToRelative(0.31f, 0.76f, 1.05f, 1.22f, 1.83f, 1.23f)
        curveToRelative(0.26f, 0.0f, 0.52f, -0.05f, 0.77f, -0.15f)
        lineToRelative(7.36f, -3.05f)
        curveToRelative(1.02f, -0.42f, 1.51f, -1.59f, 1.09f, -2.6f)
        close()
        moveTo(7.88f, 8.75f)
        curveToRelative(-0.55f, 0.0f, -1.0f, -0.45f, -1.0f, -1.0f)
        reflectiveCurveToRelative(0.45f, -1.0f, 1.0f, -1.0f)
        reflectiveCurveToRelative(1.0f, 0.45f, 1.0f, 1.0f)
        reflectiveCurveToRelative(-0.45f, 1.0f, -1.0f, 1.0f)
        close()
        moveTo(5.88f, 19.75f)
        curveToRelative(0.0f, 1.1f, 0.9f, 2.0f, 2.0f, 2.0f)
        horizontalLineToRelative(1.45f)
        lineToRelative(-3.45f, -8.34f)
        verticalLineToRelative(6.34f)
        close()
      }
    }
  }

  val Tune: ImageVector by lazy {
    materialIcon(name = "Filled.Tune") {
      materialPath {
        moveTo(3.0f, 17.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(6.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineTo(3.0f)
        close()
        moveTo(3.0f, 5.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(10.0f)
        verticalLineTo(5.0f)
        horizontalLineTo(3.0f)
        close()
        moveTo(13.0f, 21.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(8.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-8.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(6.0f)
        horizontalLineToRelative(2.0f)
        close()
        moveTo(7.0f, 9.0f)
        verticalLineToRelative(2.0f)
        horizontalLineTo(3.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(4.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(9.0f)
        horizontalLineTo(7.0f)
        close()
        moveTo(21.0f, 13.0f)
        verticalLineToRelative(-2.0f)
        horizontalLineTo(11.0f)
        verticalLineToRelative(2.0f)
        horizontalLineToRelative(10.0f)
        close()
        moveTo(15.0f, 9.0f)
        horizontalLineToRelative(2.0f)
        verticalLineTo(7.0f)
        horizontalLineToRelative(4.0f)
        verticalLineTo(5.0f)
        horizontalLineToRelative(-4.0f)
        verticalLineTo(3.0f)
        horizontalLineToRelative(-2.0f)
        verticalLineToRelative(6.0f)
        close()
      }
    }
  }

  val Undo: ImageVector by lazy {
    materialIcon(name = "AutoMirrored.Filled.Undo", autoMirror = true) {
      materialPath {
        moveTo(12.5f, 8.0f)
        curveToRelative(-2.65f, 0.0f, -5.05f, 0.99f, -6.9f, 2.6f)
        lineTo(2.0f, 7.0f)
        verticalLineToRelative(9.0f)
        horizontalLineToRelative(9.0f)
        lineToRelative(-3.62f, -3.62f)
        curveToRelative(1.39f, -1.16f, 3.16f, -1.88f, 5.12f, -1.88f)
        curveToRelative(3.54f, 0.0f, 6.55f, 2.31f, 7.6f, 5.5f)
        lineToRelative(2.37f, -0.78f)
        curveTo(21.08f, 11.03f, 17.15f, 8.0f, 12.5f, 8.0f)
        close()
      }
    }
  }

  val Verified: ImageVector by lazy {
    materialIcon(name = "Filled.Verified") {
      materialPath {
        moveTo(23.0f, 12.0f)
        lineToRelative(-2.44f, -2.79f)
        lineToRelative(0.34f, -3.69f)
        lineToRelative(-3.61f, -0.82f)
        lineTo(15.4f, 1.5f)
        lineTo(12.0f, 2.96f)
        lineTo(8.6f, 1.5f)
        lineTo(6.71f, 4.69f)
        lineTo(3.1f, 5.5f)
        lineTo(3.44f, 9.2f)
        lineTo(1.0f, 12.0f)
        lineToRelative(2.44f, 2.79f)
        lineToRelative(-0.34f, 3.7f)
        lineToRelative(3.61f, 0.82f)
        lineTo(8.6f, 22.5f)
        lineToRelative(3.4f, -1.47f)
        lineToRelative(3.4f, 1.46f)
        lineToRelative(1.89f, -3.19f)
        lineToRelative(3.61f, -0.82f)
        lineToRelative(-0.34f, -3.69f)
        lineTo(23.0f, 12.0f)
        close()
        moveTo(10.09f, 16.72f)
        lineToRelative(-3.8f, -3.81f)
        lineToRelative(1.48f, -1.48f)
        lineToRelative(2.32f, 2.33f)
        lineToRelative(5.85f, -5.87f)
        lineToRelative(1.48f, 1.48f)
        lineToRelative(-7.33f, 7.35f)
        close()
      }
    }
  }

  val VerifiedUser: ImageVector by lazy {
    materialIcon(name = "Filled.VerifiedUser") {
      materialPath {
        moveTo(12.0f, 1.0f)
        lineTo(3.0f, 5.0f)
        verticalLineToRelative(6.0f)
        curveToRelative(0.0f, 5.55f, 3.84f, 10.74f, 9.0f, 12.0f)
        curveToRelative(5.16f, -1.26f, 9.0f, -6.45f, 9.0f, -12.0f)
        verticalLineTo(5.0f)
        lineToRelative(-9.0f, -4.0f)
        close()
        moveTo(10.0f, 17.0f)
        lineToRelative(-4.0f, -4.0f)
        lineToRelative(1.41f, -1.41f)
        lineTo(10.0f, 14.17f)
        lineToRelative(6.59f, -6.59f)
        lineTo(18.0f, 9.0f)
        lineToRelative(-8.0f, 8.0f)
        close()
      }
    }
  }

  val Visibility: ImageVector by lazy {
    materialIcon(name = "Filled.Visibility") {
      materialPath {
        moveTo(12.0f, 4.5f)
        curveTo(7.0f, 4.5f, 2.73f, 7.61f, 1.0f, 12.0f)
        curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
        reflectiveCurveToRelative(9.27f, -3.11f, 11.0f, -7.5f)
        curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
        close()
        moveTo(12.0f, 17.0f)
        curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
        reflectiveCurveToRelative(2.24f, -5.0f, 5.0f, -5.0f)
        reflectiveCurveToRelative(5.0f, 2.24f, 5.0f, 5.0f)
        reflectiveCurveToRelative(-2.24f, 5.0f, -5.0f, 5.0f)
        close()
        moveTo(12.0f, 9.0f)
        curveToRelative(-1.66f, 0.0f, -3.0f, 1.34f, -3.0f, 3.0f)
        reflectiveCurveToRelative(1.34f, 3.0f, 3.0f, 3.0f)
        reflectiveCurveToRelative(3.0f, -1.34f, 3.0f, -3.0f)
        reflectiveCurveToRelative(-1.34f, -3.0f, -3.0f, -3.0f)
        close()
      }
    }
  }

  val VisibilityOff: ImageVector by lazy {
    materialIcon(name = "Filled.VisibilityOff") {
      materialPath {
        moveTo(12.0f, 7.0f)
        curveToRelative(2.76f, 0.0f, 5.0f, 2.24f, 5.0f, 5.0f)
        curveToRelative(0.0f, 0.65f, -0.13f, 1.26f, -0.36f, 1.83f)
        lineToRelative(2.92f, 2.92f)
        curveToRelative(1.51f, -1.26f, 2.7f, -2.89f, 3.43f, -4.75f)
        curveToRelative(-1.73f, -4.39f, -6.0f, -7.5f, -11.0f, -7.5f)
        curveToRelative(-1.4f, 0.0f, -2.74f, 0.25f, -3.98f, 0.7f)
        lineToRelative(2.16f, 2.16f)
        curveTo(10.74f, 7.13f, 11.35f, 7.0f, 12.0f, 7.0f)
        close()
        moveTo(2.0f, 4.27f)
        lineToRelative(2.28f, 2.28f)
        lineToRelative(0.46f, 0.46f)
        curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1.0f, 12.0f)
        curveToRelative(1.73f, 4.39f, 6.0f, 7.5f, 11.0f, 7.5f)
        curveToRelative(1.55f, 0.0f, 3.03f, -0.3f, 4.38f, -0.84f)
        lineToRelative(0.42f, 0.42f)
        lineTo(19.73f, 22.0f)
        lineTo(21.0f, 20.73f)
        lineTo(3.27f, 3.0f)
        lineTo(2.0f, 4.27f)
        close()
        moveTo(7.53f, 9.8f)
        lineToRelative(1.55f, 1.55f)
        curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
        curveToRelative(0.0f, 1.66f, 1.34f, 3.0f, 3.0f, 3.0f)
        curveToRelative(0.22f, 0.0f, 0.44f, -0.03f, 0.65f, -0.08f)
        lineToRelative(1.55f, 1.55f)
        curveToRelative(-0.67f, 0.33f, -1.41f, 0.53f, -2.2f, 0.53f)
        curveToRelative(-2.76f, 0.0f, -5.0f, -2.24f, -5.0f, -5.0f)
        curveToRelative(0.0f, -0.79f, 0.2f, -1.53f, 0.53f, -2.2f)
        close()
        moveTo(11.84f, 9.02f)
        lineToRelative(3.15f, 3.15f)
        lineToRelative(0.02f, -0.16f)
        curveToRelative(0.0f, -1.66f, -1.34f, -3.0f, -3.0f, -3.0f)
        lineToRelative(-0.17f, 0.01f)
        close()
      }
    }
  }
}
