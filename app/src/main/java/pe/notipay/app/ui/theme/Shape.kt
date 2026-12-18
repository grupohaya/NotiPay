package pe.notipay.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// Modernize Shapes - Rounded corners for modern look
val ModernizeShapes =
        Shapes(
                // Extra Small - Chips, badges
                extraSmall = RoundedCornerShape(4.dp),

                // Small - Buttons, small cards
                small = RoundedCornerShape(8.dp),

                // Medium - Cards, dialogs
                medium = RoundedCornerShape(12.dp),

                // Large - Bottom sheets, large cards
                large = RoundedCornerShape(16.dp),

                // Extra Large - Full screen dialogs
                extraLarge = RoundedCornerShape(20.dp)
        )
