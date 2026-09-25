package com.example.novastreammobile.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.novastreammobile.data.local.AnimeEntity
import com.example.novastreammobile.data.local.DownloadEntity
import com.example.novastreammobile.data.local.WatchHistoryEntity
import com.example.novastreammobile.data.repository.AnimeRepository
import com.example.novastreammobile.data.repository.DownloadRepository
import com.example.novastreammobile.data.repository.WatchHistoryRepository
import com.example.novastreammobile.di.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * ViewModel for LibraryScreen.
 * Manages anime library status, watch history items, and offline downloads.
 */
class LibraryViewModel(
    private val animeRepository: AnimeRepository = ServiceLocator.animeRepository,
    private val watchHistoryRepository: WatchHistoryRepository = ServiceLocator.watchHistoryRepository,
    private val downloadRepository: DownloadRepository = ServiceLocator.downloadRepository
) : ViewModel() {

    val libraryAnimeList: Flow<List<AnimeEntity>> = animeRepository.getAllAnime()
    val downloadsList: Flow<List<DownloadEntity>> = downloadRepository.getAllDownloads()
    val historyList: Flow<List<WatchHistoryEntity>> = watchHistoryRepository.getAllHistory()

    fun updateStatus(animeId: String, status: String) {
        viewModelScope.launch(Dispatchers.IO) {
            animeRepository.updateStatus(animeId, status)
        }
    }

    fun deleteAnime(animeId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            animeRepository.deleteAnime(animeId)
        }
    }

    fun deleteHistoryItem(videoId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            watchHistoryRepository.deleteHistoryItem(videoId)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            watchHistoryRepository.clearAll()
        }
    }

    fun pauseDownload(context: android.content.Context, downloadId: String) {
        com.example.novastreammobile.data.download.EpisodeDownloadManager.pauseDownload(context, downloadId)
    }

    fun resumeDownload(context: android.content.Context, downloadId: String) {
        com.example.novastreammobile.data.download.EpisodeDownloadManager.resumeDownload(context, downloadId)
    }

    fun cancelDownload(context: android.content.Context, downloadId: String) {
        com.example.novastreammobile.data.download.EpisodeDownloadManager.cancelDownload(context, downloadId)
    }

    fun deleteDownload(downloadId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            downloadRepository.deleteDownload(downloadId)
        }
    }

    fun clearAllDownloads() {
        viewModelScope.launch(Dispatchers.IO) {
            downloadRepository.clearAll()
        }
    }
}
