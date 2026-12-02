package com.tmp.fileadmin.ui.pager

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.accompanist.pager.ExperimentalPagerApi
import com.google.accompanist.pager.HorizontalPager
import com.google.accompanist.pager.rememberPagerState
import com.tmp.fileadmin.core.model.FileSourceId
import com.tmp.fileadmin.di.AppModule
import com.tmp.fileadmin.ui.explorer.ExplorerScreen
import kotlinx.coroutines.launch

@OptIn(ExperimentalPagerApi::class)
@Composable
fun MainPagerScreen() {
    val pagerState = rememberPagerState()
    val scope = rememberCoroutineScope()

    val pages = listOf(
        "/data/local/tmp" to FileSourceId.TMP,
        "/sdcard" to FileSourceId.SDCARD
    )

    // Fábrica de ViewModels: una instancia por página, recordada para no recrearla
    val viewModels = remember {
        pages.map { (_, sourceId) ->
            AppModule.provideExplorerViewModel(sourceId)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Indicador superior (también se puede tocar para saltar)
        ScrollableTabRow(
            selectedTabIndex = pagerState.currentPage,
            indicator = { tabPositions ->
                TabRowDefaults.Indicator(
                    Modifier.tabIndicatorOffset(tabPositions[pagerState.currentPage])
                )
            },
            edgePadding = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            pages.forEachIndexed { index, (label, _) ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(index) }
                    },
                    text = {
                        Text(
                            text = label,
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                )
            }
        }

        // Las dos páginas deslizables
        HorizontalPager(
            count = pages.size,
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { pageIndex ->
            ExplorerScreen(
                sourceId = pages[pageIndex].second,
                viewModel = viewModels[pageIndex],
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}