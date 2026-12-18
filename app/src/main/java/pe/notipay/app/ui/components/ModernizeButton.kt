package pe.notipay.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/** Primary button styled for Modernize theme */
@Composable
fun ModernizePrimaryButton(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        enabled: Boolean = true,
        icon: ImageVector? = null
) {
  Button(
          onClick = onClick,
          modifier = modifier.height(56.dp),
          enabled = enabled,
          shape = MaterialTheme.shapes.small,
          colors =
                  ButtonDefaults.buttonColors(
                          containerColor = MaterialTheme.colorScheme.primary,
                          contentColor = MaterialTheme.colorScheme.onPrimary
                  ),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
  ) {
    if (icon != null) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(text = text, style = MaterialTheme.typography.labelLarge)
  }
}

/** Secondary button styled for Modernize theme */
@Composable
fun ModernizeSecondaryButton(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        enabled: Boolean = true,
        icon: ImageVector? = null
) {
  OutlinedButton(
          onClick = onClick,
          modifier = modifier.height(56.dp),
          enabled = enabled,
          shape = MaterialTheme.shapes.small,
          colors =
                  ButtonDefaults.outlinedButtonColors(
                          contentColor = MaterialTheme.colorScheme.primary
                  ),
          contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
  ) {
    if (icon != null) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(20.dp))
      Spacer(modifier = Modifier.width(8.dp))
    }
    Text(text = text, style = MaterialTheme.typography.labelLarge)
  }
}

/** Text button styled for Modernize theme */
@Composable
fun ModernizeTextButton(
        text: String,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
        enabled: Boolean = true,
        icon: ImageVector? = null
) {
  TextButton(
          onClick = onClick,
          modifier = modifier,
          enabled = enabled,
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)
  ) {
    if (icon != null) {
      Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(modifier = Modifier.width(4.dp))
    }
    Text(text = text, style = MaterialTheme.typography.labelMedium)
  }
}
