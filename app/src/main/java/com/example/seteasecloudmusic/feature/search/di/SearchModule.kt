package com.example.seteasecloudmusic.feature.search.di

import com.example.seteasecloudmusic.core.download.DownloadTrackUrlResolver
import com.example.seteasecloudmusic.core.player.TrackPlaybackPreparer
import com.example.seteasecloudmusic.feature.search.data.SearchRepositoryImpl
import com.example.seteasecloudmusic.feature.search.domain.SearchRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt 依赖注入模块：绑定搜索仓库、曲目播放准备与下载直链解析接口到 [SearchRepositoryImpl]。
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class SearchModule {
    @Binds
    @Singleton
    abstract fun bindSearchRepository(
        impl: SearchRepositoryImpl
    ): SearchRepository

    @Binds
    @Singleton
    abstract fun bindTrackPlaybackPreparer(
        impl: SearchRepositoryImpl
    ): TrackPlaybackPreparer

    @Binds
    @Singleton
    abstract fun bindDownloadTrackUrlResolver(
        impl: SearchRepositoryImpl
    ): DownloadTrackUrlResolver
}