package com.maxaseel.mybudgetpro.di

import androidx.annotation.VisibleForTesting
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.google.gson.Gson
import com.squareup.picasso.Picasso
import dagger.BindsInstance
import dagger.Component
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import okhttp3.OkHttpClient
import com.maxaseel.mybudgetpro.MyApplication
import com.maxaseel.mybudgetpro.activity.BackupRestoreActivity
import com.maxaseel.mybudgetpro.activity.BaseActivity
import com.maxaseel.mybudgetpro.activity.CsvImportActivity
import com.maxaseel.mybudgetpro.activity.EditActivity
import com.maxaseel.mybudgetpro.activity.ExpenseEdit
import com.maxaseel.mybudgetpro.activity.MyExpensesV2
import com.maxaseel.mybudgetpro.activity.PreferenceActivity
import com.maxaseel.mybudgetpro.activity.ProtectedFragmentActivity
import com.maxaseel.mybudgetpro.db2.Repository
import com.maxaseel.mybudgetpro.delegate.CategoryDelegate
import com.maxaseel.mybudgetpro.delegate.SplitDelegate
import com.maxaseel.mybudgetpro.delegate.TransferDelegate
import com.maxaseel.mybudgetpro.dialog.ArchiveDialogFragment
import com.maxaseel.mybudgetpro.dialog.BaseDialogFragment
import com.maxaseel.mybudgetpro.dialog.ContribDialogFragment
import com.maxaseel.mybudgetpro.dialog.DebtDetailsDialogFragment
import com.maxaseel.mybudgetpro.dialog.DonateDialogFragment
import com.maxaseel.mybudgetpro.dialog.ExtendProLicenceDialogFragment
import com.maxaseel.mybudgetpro.dialog.RemindRateDialogFragment
import com.maxaseel.mybudgetpro.dialog.TransactionDetailFragment
import com.maxaseel.mybudgetpro.dialog.TransactionListComposeDialogFragment
import com.maxaseel.mybudgetpro.dialog.VersionDialogFragment
import com.maxaseel.mybudgetpro.dialog.select.SelectFromTableDialogFragment
import com.maxaseel.mybudgetpro.feature.BankingFeature
import com.maxaseel.mybudgetpro.feature.FeatureManager
import com.maxaseel.mybudgetpro.feature.OcrFeature
import com.maxaseel.mybudgetpro.fragment.CsvImportDataFragment
import com.maxaseel.mybudgetpro.fragment.CsvImportParseFragment
import com.maxaseel.mybudgetpro.fragment.HistoryChart
import com.maxaseel.mybudgetpro.fragment.PartiesList
import com.maxaseel.mybudgetpro.fragment.PlannerFragment.PlanInstanceViewHolder
import com.maxaseel.mybudgetpro.fragment.StaleImagesList
import com.maxaseel.mybudgetpro.fragment.SyncBackendList
import com.maxaseel.mybudgetpro.fragment.TemplatesList
import com.maxaseel.mybudgetpro.fragment.preferences.BasePreferenceFragment
import com.maxaseel.mybudgetpro.fragment.preferences.PreferencesContribFragment
import com.maxaseel.mybudgetpro.model.CurrencyContext
import com.maxaseel.mybudgetpro.preference.CalendarListPreferenceDialogFragmentCompat
import com.maxaseel.mybudgetpro.preference.PrefHandler
import com.maxaseel.mybudgetpro.preference.SecurePreferenceDataStore
import com.maxaseel.mybudgetpro.provider.BaseTransactionProvider
import com.maxaseel.mybudgetpro.provider.PlannerUtils
import com.maxaseel.mybudgetpro.retrofit.ExchangeRateService
import com.maxaseel.mybudgetpro.service.DailyExchangeRateDownloadService
import com.maxaseel.mybudgetpro.service.PlanExecutor
import com.maxaseel.mybudgetpro.service.PlanNotificationClickHandler
import com.maxaseel.mybudgetpro.sync.SyncAdapter
import com.maxaseel.mybudgetpro.task.GrisbiImportTask
import com.maxaseel.mybudgetpro.util.ExchangeRateHandler
import com.maxaseel.mybudgetpro.util.ICurrencyFormatter
import com.maxaseel.mybudgetpro.util.config.Configurator
import com.maxaseel.mybudgetpro.util.crashreporting.CrashHandler
import com.maxaseel.mybudgetpro.util.licence.LicenceHandler
import com.maxaseel.mybudgetpro.util.tracking.Tracker
import com.maxaseel.mybudgetpro.viewmodel.BaseFunctionalityViewModel
import com.maxaseel.mybudgetpro.viewmodel.BaseViewModel
import com.maxaseel.mybudgetpro.viewmodel.BudgetListViewModel
import com.maxaseel.mybudgetpro.viewmodel.BudgetViewModel
import com.maxaseel.mybudgetpro.viewmodel.BudgetViewModel2
import com.maxaseel.mybudgetpro.viewmodel.ContentResolvingAndroidViewModel
import com.maxaseel.mybudgetpro.viewmodel.CurrencyViewModel
import com.maxaseel.mybudgetpro.viewmodel.DebtOverViewViewModel
import com.maxaseel.mybudgetpro.viewmodel.DebtViewModel
import com.maxaseel.mybudgetpro.viewmodel.DistributionViewModel
import com.maxaseel.mybudgetpro.viewmodel.ExportViewModel
import com.maxaseel.mybudgetpro.viewmodel.FeatureViewModel
import com.maxaseel.mybudgetpro.viewmodel.LicenceValidationViewModel
import com.maxaseel.mybudgetpro.viewmodel.MyExpensesViewModel
import com.maxaseel.mybudgetpro.viewmodel.OcrViewModel
import com.maxaseel.mybudgetpro.viewmodel.OnboardingViewModel
import com.maxaseel.mybudgetpro.viewmodel.PlannerViewModel
import com.maxaseel.mybudgetpro.viewmodel.PriceHistoryViewModel
import com.maxaseel.mybudgetpro.viewmodel.PrintLayoutConfigurationViewModel
import com.maxaseel.mybudgetpro.viewmodel.RestoreViewModel
import com.maxaseel.mybudgetpro.viewmodel.RoadmapViewModel
import com.maxaseel.mybudgetpro.viewmodel.SettingsViewModel
import com.maxaseel.mybudgetpro.viewmodel.TemplatesListViewModel
import com.maxaseel.mybudgetpro.viewmodel.TransactionEditViewModel
import com.maxaseel.mybudgetpro.viewmodel.UpgradeHandlerViewModel
import com.maxaseel.mybudgetpro.widget.AbstractListWidget
import com.maxaseel.mybudgetpro.widget.AccountRemoteViewsFactory
import com.maxaseel.mybudgetpro.widget.BudgetWidget
import com.maxaseel.mybudgetpro.widget.TemplateRemoteViewsFactory

@Singleton
@Component(
    modules = [
        AppModule::class, UiModule::class, NetworkModule::class, LicenceModule::class,
        DataModule::class, CoroutineModule::class, ViewModelModule::class, FeatureModule::class,
        CrashHandlerModule::class, SyncModule::class, ConfigurationModule::class
    ]
)
interface AppComponent {
    @Component.Builder
    interface Builder {
        @BindsInstance
        fun applicationContext(applicationContext: MyApplication): Builder

        fun licenceModule(licenceModule: LicenceModule): Builder

        fun coroutineModule(coroutineModule: CoroutineModule): Builder

        fun viewModelModule(viewModelModule: ViewModelModule): Builder

        fun dataModule(dataModule: DataModule): Builder

        fun featureModule(featureModule: FeatureModule): Builder

        fun crashHandlerModule(crashHandlerModule: CrashHandlerModule): Builder

        fun uiModule(uiModule: UiModule): Builder

        fun networkModule(networkModule: NetworkModule): Builder

        fun appmodule(appModule: AppModule): Builder

        fun configurationModule(configurationModule: ConfigurationModule): Builder

        fun build(): AppComponent
    }

    fun crashHandler(): CrashHandler

    fun tracker(): Tracker

    fun prefHandler(): PrefHandler

    @VisibleForTesting
    @Named(DATABASE_NAME)
    fun databaseNameProvider(): (Boolean) -> String

    fun licenceHandler(): LicenceHandler

    @Named(USER_COUNTRY)
    fun userCountry(): String

    fun currencyContext(): CurrencyContext

    fun currencyFormatter(): ICurrencyFormatter

    fun exchangeRateService(): ExchangeRateService

    fun picasso(): Picasso

    fun myApplication(): MyApplication

    fun repository(): Repository

    fun gson(): Gson

    fun ocrFeature(): OcrFeature?

    fun bankingFeature(): BankingFeature?

    fun okHttpClientBuilder(): OkHttpClient.Builder

    fun featureManager(): FeatureManager

    fun plannerUtils(): PlannerUtils

    fun coroutineDispatcher(): CoroutineDispatcher

    fun preferencesDataStore(): DataStore<Preferences>

    fun securePreferenceDataStore(): SecurePreferenceDataStore

    fun configurator(): Configurator

    fun exchangeRateHandler(): ExchangeRateHandler

    fun inject(application: MyApplication)

    fun inject(expenseEdit: ExpenseEdit)

    fun inject(myExpenses: MyExpensesV2)

    fun inject(preferenceActivity: PreferenceActivity)

    fun inject(protectedFragmentActivity: ProtectedFragmentActivity)

    fun inject(transactionDetailFragment: TransactionDetailFragment)

    fun inject(staleImagesList: StaleImagesList)

    fun inject(templatesList: TemplatesList)

    fun inject(transactionListComposeDialogFragment: TransactionListComposeDialogFragment)

    fun inject(contribDialogFragment: ContribDialogFragment)

    fun inject(roadmapViewModel: RoadmapViewModel)

    fun inject(historyChart: HistoryChart)

    fun inject(donateDialogFragment: DonateDialogFragment)

    fun inject(syncBackendList: SyncBackendList)

    fun inject(transactionProvider: BaseTransactionProvider)

    fun inject(onboardingViewModel: OnboardingViewModel)

    fun inject(budgetViewModel: BudgetViewModel)

    fun inject(baseViewModel: BaseViewModel)

    fun inject(contentResolvingAndroidViewModel: ContentResolvingAndroidViewModel)

    fun inject(plannerViewModel: PlannerViewModel)

    fun inject(transactionEditViewModel: TransactionEditViewModel)

    fun inject(currencyViewModel: CurrencyViewModel)

    fun inject(settingsViewModel: SettingsViewModel)

    fun inject(upgradeHandlerViewModel: UpgradeHandlerViewModel)

    fun inject(selectFromTableDialogFragment: SelectFromTableDialogFragment)

    fun inject(remindRateDialogFragment: RemindRateDialogFragment)

    fun inject(templateRemoteViewsFactory: TemplateRemoteViewsFactory)

    fun inject(accountRemoteViewsFactory: AccountRemoteViewsFactory)

    fun inject(abstractListWidget: AbstractListWidget)

    fun inject(budgetWidget: BudgetWidget)

    fun inject(planInstanceViewHolder: PlanInstanceViewHolder)

    fun inject(basePreferenceFragment: BasePreferenceFragment)

    fun inject(clpdfc: CalendarListPreferenceDialogFragmentCompat)

    fun inject(extendProLicenceDialogFragment: ExtendProLicenceDialogFragment)

    fun inject(versionDialogFragment: VersionDialogFragment)

    fun inject(baseActivity: BaseActivity)

    fun inject(ocrViewModel: OcrViewModel)

    fun inject(baseDialogFragment: BaseDialogFragment)

    fun inject(csvImportParseFragment: CsvImportParseFragment)

    fun inject(featureViewModel: FeatureViewModel)

    fun inject(csvImportDataFragment: CsvImportDataFragment)

    fun inject(debtViewModel: DebtViewModel)

    fun inject(debtOverViewViewModel: DebtOverViewViewModel)

    fun inject(debtDetailsDialogFragment: DebtDetailsDialogFragment)

    fun inject(transactionDelegate: CategoryDelegate)

    fun inject(transactionDelegate: SplitDelegate)

    fun inject(transactionDelegate: TransferDelegate)

    fun inject(exportViewModel: ExportViewModel)

    fun inject(partiesList: PartiesList)

    fun inject(distributionViewModel: DistributionViewModel)

    fun inject(distributionViewModel: BudgetViewModel2)

    fun inject(grisbiImportTask: GrisbiImportTask)

    fun inject(licenceValidationViewModel: LicenceValidationViewModel)

    fun inject(baseFunctionalityViewModel: BaseFunctionalityViewModel)

    fun inject(syncAdapter: SyncAdapter)

    fun inject(myExpensesViewModel: MyExpensesViewModel)

    fun inject(restoreViewModel: RestoreViewModel)

    fun inject(planExecutor: PlanExecutor)

    fun inject(csvImportActivity: CsvImportActivity)

    fun inject(preferencesContribFragment: PreferencesContribFragment)

    fun inject(archiveDialogFragment: ArchiveDialogFragment)

    fun inject(budgetListViewModel: BudgetListViewModel)

    fun inject(dailyExchangeRateService: DailyExchangeRateDownloadService)

    fun inject(printLayoutConfigurationViewModel: PrintLayoutConfigurationViewModel)

    fun inject(templatesListViewModel: TemplatesListViewModel)

    fun inject(priceHistoryViewModel: PriceHistoryViewModel)

    fun inject(editActivity: EditActivity)

    fun inject(planNotificationClickHandler: PlanNotificationClickHandler)

    fun inject(backupRestoreActivity: BackupRestoreActivity)

    companion object {
        const val USER_COUNTRY: String = "userCountry"
        const val DATABASE_NAME: String = "databaseName"
        const val UI_SETTINGS_DATASTORE_NAME: String = "uiSettings"
    }
}
