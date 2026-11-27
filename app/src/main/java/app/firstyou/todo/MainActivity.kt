package app.firstyou.todo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import app.firstyou.todo.ui.TodoScreen
import app.firstyou.todo.ui.TodoViewModel
import app.firstyou.todo.ui.theme.FirstTodoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TodoApp).container
        setContent {
            val viewModel: TodoViewModel = viewModel(factory = TodoViewModel.factory(container))
            val state by viewModel.state.collectAsState()
            FirstTodoTheme(dark = state.settings.dark, accent = Color(state.settings.accent)) {
                TodoScreen(state, viewModel)
            }
        }
    }
}
