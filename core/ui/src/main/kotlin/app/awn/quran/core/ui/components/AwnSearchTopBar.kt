package app.awn.quran.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import app.awn.quran.core.ui.R
import app.awn.quran.core.ui.theme.Awn
import app.awn.quran.core.ui.theme.AwnSpacing
import app.awn.quran.core.ui.theme.AwnTypography
import app.awn.quran.core.ui.theme.hairline
import app.awn.quran.core.ui.theme.mutedContent

/**
 * A top bar that is a search field, with the keyboard open: a back arrow, the text, and a button
 * that clears it. [placeholder] shows while the field is empty and names it for a screen reader.
 */
@Composable
fun AwnSearchTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    clearDescription: String,
    backDescription: String,
    onBack: () -> Unit,
) {
    val field = Awn.field
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    Row(
        modifier =
            Modifier.fillMaxWidth()
                .background(field.background)
                .hairlineBottom(field.hairline)
                .windowInsetsPadding(WindowInsets.statusBars)
                .heightIn(min = AwnSpacing.topBarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AwnIconButton(
            icon = R.drawable.ic_ui_arrow_back,
            contentDescription = backDescription,
            onClick = onBack,
        )
        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle =
                AwnTypography.body.copy(
                    color = field.content,
                    textDirection = TextDirection.Content,
                ),
            cursorBrush = SolidColor(field.buttonFill),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            modifier =
                Modifier.weight(1f).focusRequester(focusRequester).semantics {
                    contentDescription = placeholder
                },
            decorationBox = { innerTextField ->
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = AwnTypography.body,
                        color = field.mutedContent,
                    )
                }
                innerTextField()
            },
        )
        if (query.isNotEmpty()) {
            AwnIconButton(
                icon = R.drawable.ic_ui_close,
                contentDescription = clearDescription,
                onClick = { onQueryChange("") },
            )
        }
    }
}
