package mirror.render

import io.github.classgraph.AnnotationInfoList
import io.github.classgraph.AnnotationParameterValueList
import sergio.sastre.composable.preview.scanner.android.AndroidPreviewInfo
import sergio.sastre.composable.preview.scanner.core.preview.mappers.ComposablePreviewInfoMapper
import sergio.sastre.composable.preview.scanner.core.preview.mappers.ComposablePreviewMapperCreator
import sergio.sastre.composable.preview.scanner.core.preview.mappers.ComposablePreviewWithPreviewParameterMapper
import sergio.sastre.composable.preview.scanner.core.scanner.ComposablePreviewScanner
import sergio.sastre.composable.preview.scanner.core.scanner.config.classpath.previewfinder.ClasspathPreviewsFinder
import java.lang.reflect.Method

/** Older Compose Multiplatform releases emit a distinct, binary-retained annotation on Android. */
internal class MultiplatformPreviewScanner : ComposablePreviewScanner<AndroidPreviewInfo>(
    findComposableWithPreviewsInClass = ClasspathPreviewsFinder(
        annotationToScanClassName = "$PACKAGE.Preview",
        previewInfoMapper = object : ComposablePreviewInfoMapper<AndroidPreviewInfo> {
            override fun mapToComposablePreviewInfo(parameters: AnnotationParameterValueList) = AndroidPreviewInfo(
                name = parameters["name"]?.value as? String ?: "",
                group = parameters["group"]?.value as? String ?: "",
                widthDp = parameters["widthDp"]?.value as? Int ?: -1,
                heightDp = parameters["heightDp"]?.value as? Int ?: -1,
                locale = parameters["locale"]?.value as? String ?: "",
                showBackground = parameters["showBackground"]?.value as? Boolean ?: false,
                backgroundColor = parameters["backgroundColor"]?.value as? Long ?: 0L,
            )
        },
        previewMapperCreator = object : ComposablePreviewMapperCreator<AndroidPreviewInfo> {
            override fun createComposablePreviewMapper(
                previewMethod: Method,
                previewInfo: AndroidPreviewInfo,
                annotationsInfo: AnnotationInfoList?,
            ) = ComposablePreviewWithPreviewParameterMapper("$PACKAGE.PreviewParameter", previewMethod, previewInfo, annotationsInfo)
        },
    ),
    defaultPackageTreesOfCrossModuleCustomPreviews = listOf(PACKAGE),
) {
    companion object {
        private const val PACKAGE = "org.jetbrains.compose.ui.tooling.preview"

        fun isAvailable() = MultiplatformPreviewScanner::class.java
            .getResource("/${PACKAGE.replace('.', '/')}/Preview.class") != null
    }
}
