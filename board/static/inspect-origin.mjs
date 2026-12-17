const designPath = /(?:^|[./:_-])(?:design[./_-]?system|ui[./_-]?kit|components|theme)(?:$|[./:_-])/i;

export function componentOrigin(qualified, declaration, caller) {
  if (declaration) {
    return designPath.test(declaration.pkg) || designPath.test(declaration.file) ||
      (caller && declaration.module !== caller.module) ? 'App design system' : 'App';
  }
  if (qualified?.startsWith('androidx.compose.material3.')) return 'Material 3';
  if (qualified?.startsWith('androidx.compose.material.')) return 'Material';
  if (qualified?.startsWith('androidx.compose.foundation.')) return 'Foundation';
  if (qualified?.startsWith('androidx.compose.')) return 'Compose';
}
