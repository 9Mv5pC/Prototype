package com.prototype.browser.downloads

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class DownloadsModule {
    @Binds
    abstract fun bindMediaResolver(impl: RealMediaResolver): MediaResolver
}
