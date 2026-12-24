package com.lichader.hipda

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.bumptech.glide.Glide
import com.lichader.hipda.di.SingletonEntryPoint
import com.lichader.hipda.glide.MyGlideModule
import dagger.hilt.android.EntryPointAccessors
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlideSetupTest {

    @After
    fun tearDown() {
        Glide.tearDown()
    }

    @Test
    fun glideInitializesWithAppModule() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotNull(Glide.get(context))
    }

    @Test
    fun glideModuleSharesAppSingletons() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val deps = EntryPointAccessors.fromApplication(context, MyGlideModule.Dependencies::class.java)
        assertSame(SingletonEntryPoint.get().settings(), deps.settings())
        assertSame(SingletonEntryPoint.get().cachedDns(), deps.cachedDns())
    }
}
