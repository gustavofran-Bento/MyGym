package com.gustavobento.mygym

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.gustavobento.mygym.navigation.DiaryKey
import com.gustavobento.mygym.navigation.LoginKey
import com.gustavobento.mygym.navigation.MyGymApp
import com.gustavobento.mygym.ui.theme.MyGymTheme

/**
 * A ÚNICA Activity do app. Ela só define o tema e entrega o conteúdo ao Compose;
 * a troca entre as telas é feita pelo Navigation 3 em [MyGymApp].
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // O app é sempre escuro: ícones da barra de status e de navegação sempre claros,
        // mesmo que o celular esteja no tema claro.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)

        // Sessão salva: abre direto no Diário. Senão, começa no Login.
        val startKey = if (appContainer.authRepository.hasSession()) DiaryKey else LoginKey

        setContent {
            MyGymTheme {
                MyGymApp(startKey = startKey)
            }
        }
    }
}
