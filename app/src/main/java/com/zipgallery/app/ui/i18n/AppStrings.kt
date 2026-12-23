package com.zipgallery.app.ui.i18n

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.zipgallery.app.data.model.AppLanguage
import com.zipgallery.app.util.Formatters

@Immutable
data class AppStrings(
    val language: AppLanguage,
    val appName: String,
    val subtitleTemplate: (sections: Int, images: Int) -> String,
    val addZip: String,
    val scanDownloads: String,
    val emptyTitle: String,
    val emptyDescription: String,
    val emptyHint: String,
    val imageCount: (count: Int) -> String,
    val sortTitle: String,
    val sortDateNewest: String,
    val sortDateOldest: String,
    val sortNameAsc: String,
    val sortNameDesc: String,
    val languageSwitchLabel: String,
    val languageBengali: String,
    val languageEnglish: String,
    val extractingTitle: String,
    val extractingProgressArchive: (current: Int, total: Int) -> String,
    val extractingImagesFound: (count: Int) -> String,
    val cancel: String,
    val confirm: String,
    val delete: String,
    val share: String,
    val saveToGallery: String,
    val selectAll: String,
    val selectSection: String,
    val deselectAll: String,
    val selectedCount: (count: Int) -> String,
    val deleteSection: String,
    val deleteSectionConfirmTitle: (name: String) -> String,
    val deleteSectionConfirmBody: (count: Int) -> String,
    val deleteImagesConfirmTitle: (count: Int) -> String,
    val deleteImagesConfirmBody: String,
    val saveSectionToGallery: String,
    val shareSection: String,
    val moreOptions: String,
    val close: String,
    val imageInfo: String,
    val infoFileName: String,
    val infoPath: String,
    val infoSize: String,
    val infoSection: String,
    val infoDimensions: String,
    val viewerHint: String,
    val downloadsSheetTitle: String,
    val downloadsPickFolder: String,
    val downloadsChangeFolder: String,
    val downloadsRescan: String,
    val downloadsEmptyGranted: String,
    val downloadsPermissionNote: String,
    val downloadsAlreadyImported: String,
    val downloadsImportSelected: (count: Int) -> String,
    val downloadsScanning: String,
    val importCompleteSummary: (archives: Int, images: Int, empty: Int, failed: Int) -> String,
    val savedSummary: (saved: Int, failed: Int) -> String,
    val deletedImagesSummary: (count: Int) -> String,
    val deletedSectionSummary: (name: String) -> String,
    val noImagesToSave: String,
    val noImagesToShare: String,
    val storagePermissionNeeded: String,
    val shareChooserTitle: String,
    val importMenuTitle: String,
    val pickFromFiles: String,
    val expandSection: String,
    val collapseSection: String,
    val savingProgress: String,
    val sectionLabel: String,
)

private fun bengaliStrings() = AppStrings(
    language = AppLanguage.BENGALI,
    appName = "জিপ গ্যালারি",
    subtitleTemplate = { sections, images ->
        "${Formatters.formatNumber(sections, AppLanguage.BENGALI)}টি ফোল্ডার · ${Formatters.formatNumber(images, AppLanguage.BENGALI)}টি ছবি"
    },
    addZip = "ZIP যোগ করুন",
    scanDownloads = "ডাউনলোড ফোল্ডার স্ক্যান করুন",
    emptyTitle = "আপনার গ্যালারি এখন খালি",
    emptyDescription = "ZIP ফাইল যোগ করুন — প্রতিটি ZIP আলাদা ফোল্ডারে সারিবদ্ধ ও সঠিক ক্রমে সাজিয়ে দেখানো হবে, যাতে কোনো ছবি এলোমেলো না হয়।",
    emptyHint = "একাধিক ZIP একসাথে নির্বাচন করা যাবে। বাংলা ও ইউনিকোড নাম সম্পূর্ণ সমর্থিত।",
    imageCount = { count -> "${Formatters.formatNumber(count, AppLanguage.BENGALI)}টি ছবি" },
    sortTitle = "সাজানোর ক্রম",
    sortDateNewest = "নতুন আমদানি আগে",
    sortDateOldest = "পুরনো আমদানি আগে",
    sortNameAsc = "ZIP নাম (ক → হ / A → Z)",
    sortNameDesc = "ZIP নাম (হ → ক / Z → A)",
    languageSwitchLabel = "ভাষা",
    languageBengali = "বাংলা",
    languageEnglish = "English",
    extractingTitle = "ZIP এক্সট্র্যাক্ট হচ্ছে…",
    extractingProgressArchive = { current, total ->
        "ফাইল ${Formatters.formatNumber(current, AppLanguage.BENGALI)} / ${Formatters.formatNumber(total, AppLanguage.BENGALI)}"
    },
    extractingImagesFound = { count ->
        "${Formatters.formatNumber(count, AppLanguage.BENGALI)}টি ছবি বের হয়েছে"
    },
    cancel = "বাতিল",
    confirm = "নিশ্চিত করুন",
    delete = "মুছুন",
    share = "শেয়ার",
    saveToGallery = "গ্যালারিতে সেভ",
    selectAll = "সব নির্বাচন",
    selectSection = "পুরো সেকশন নির্বাচন",
    deselectAll = "নির্বাচন বাতিল",
    selectedCount = { count -> "${Formatters.formatNumber(count, AppLanguage.BENGALI)}টি নির্বাচিত" },
    deleteSection = "সেকশন মুছুন",
    deleteSectionConfirmTitle = { name -> "“$name” মুছে ফেলবেন?" },
    deleteSectionConfirmBody = { count ->
        "এই সেকশনের সব ${Formatters.formatNumber(count, AppLanguage.BENGALI)}টি এক্সট্র্যাক্ট করা ছবি অ্যাপ থেকে স্থায়ীভাবে মুছে যাবে। মূল ZIP ফাইল অক্ষত থাকবে।"
    },
    deleteImagesConfirmTitle = { count ->
        "${Formatters.formatNumber(count, AppLanguage.BENGALI)}টি ছবি মুছে ফেলবেন?"
    },
    deleteImagesConfirmBody = "নির্বাচিত ছবিগুলো অ্যাপের স্টোরেজ থেকে স্থায়ীভাবে মুছে যাবে। মূল ZIP ফাইল অক্ষত থাকবে।",
    saveSectionToGallery = "সব ছবি গ্যালারিতে সেভ",
    shareSection = "সেকশন শেয়ার করুন",
    moreOptions = "আরও অপশন",
    close = "বন্ধ করুন",
    imageInfo = "ছবির তথ্য",
    infoFileName = "ফাইলের নাম",
    infoPath = "ZIP ভেতরের পথ",
    infoSize = "সাইজ",
    infoSection = "সেকশন",
    infoDimensions = "রেজোলিউশন",
    viewerHint = "জুম করতে দুই আঙুলে চিমটি বা ডাবল-ট্যাপ করুন",
    downloadsSheetTitle = "ডাউনলোড ফোল্ডারের ZIP ফাইল",
    downloadsPickFolder = "ডাউনলোড ফোল্ডার নির্বাচন করুন",
    downloadsChangeFolder = "ফোল্ডার পরিবর্তন",
    downloadsRescan = "আবার স্ক্যান",
    downloadsEmptyGranted = "নির্বাচিত ফোল্ডারে কোনো ZIP ফাইল পাওয়া যায়নি।",
    downloadsPermissionNote = "Android এর নিরাপদ স্টোরেজ (Scoped Storage) ব্যবহার করে একবার আপনার Download ফোল্ডার দেখিয়ে দিন — এরপর অ্যাপটি মনে রাখবে।",
    downloadsAlreadyImported = "ইতিমধ্যে আমদানি করা",
    downloadsImportSelected = { count ->
        "আমদানি করুন (${Formatters.formatNumber(count, AppLanguage.BENGALI)})"
    },
    downloadsScanning = "ফোল্ডার স্ক্যান হচ্ছে…",
    importCompleteSummary = { archives, images, empty, failed ->
        buildString {
            if (archives > 0) {
                append("${Formatters.formatNumber(archives, AppLanguage.BENGALI)}টি ZIP থেকে ${Formatters.formatNumber(images, AppLanguage.BENGALI)}টি ছবি যোগ হয়েছে।")
            }
            if (empty > 0) {
                if (isNotEmpty()) append(" ")
                append("${Formatters.formatNumber(empty, AppLanguage.BENGALI)}টিতে কোনো ছবি নেই।")
            }
            if (failed > 0) {
                if (isNotEmpty()) append(" ")
                append("${Formatters.formatNumber(failed, AppLanguage.BENGALI)}টি ব্যর্থ হয়েছে।")
            }
            if (isEmpty()) append("কোনো ZIP আমদানি করা যায়নি।")
        }
    },
    savedSummary = { saved, failed ->
        if (failed == 0) {
            "${Formatters.formatNumber(saved, AppLanguage.BENGALI)}টি ছবি ফোনের গ্যালারিতে (Pictures/Zip Gallery) সেভ হয়েছে।"
        } else {
            "${Formatters.formatNumber(saved, AppLanguage.BENGALI)}টি সেভ হয়েছে, ${Formatters.formatNumber(failed, AppLanguage.BENGALI)}টি ব্যর্থ।"
        }
    },
    deletedImagesSummary = { count ->
        "${Formatters.formatNumber(count, AppLanguage.BENGALI)}টি ছবি মুছে ফেলা হয়েছে।"
    },
    deletedSectionSummary = { name -> "“$name” সেকশন মুছে ফেলা হয়েছে।" },
    noImagesToSave = "সেভ করার জন্য কোনো ছবি নেই।",
    noImagesToShare = "শেয়ার করার জন্য কোনো ছবি নেই।",
    storagePermissionNeeded = "ছবি গ্যালারিতে সেভ করতে স্টোরেজ অনুমতি প্রয়োজন।",
    shareChooserTitle = "ছবি শেয়ার করুন",
    importMenuTitle = "ZIP ফাইল আমদানি",
    pickFromFiles = "ফোন থেকে ZIP নির্বাচন করুন",
    expandSection = "বড় করুন",
    collapseSection = "গুটিয়ে রাখুন",
    savingProgress = "গ্যালারিতে সেভ হচ্ছে…",
    sectionLabel = "সেকশন",
)

private fun englishStrings() = AppStrings(
    language = AppLanguage.ENGLISH,
    appName = "Zip Gallery",
    subtitleTemplate = { sections, images ->
        "$sections ${if (sections == 1) "folder" else "folders"} · $images ${if (images == 1) "image" else "images"}"
    },
    addZip = "Add ZIP",
    scanDownloads = "Scan Downloads",
    emptyTitle = "Your gallery is empty",
    emptyDescription = "Import ZIP files to extract each archive into its own clean, naturally sorted 3-column section — just like a desktop file manager.",
    emptyHint = "Multi-select supported. Unicode & Bengali file names are preserved cleanly.",
    imageCount = { count -> "$count ${if (count == 1) "image" else "images"}" },
    sortTitle = "Sort sections",
    sortDateNewest = "Import date (newest first)",
    sortDateOldest = "Import date (oldest first)",
    sortNameAsc = "ZIP name (A → Z)",
    sortNameDesc = "ZIP name (Z → A)",
    languageSwitchLabel = "Language",
    languageBengali = "বাংলা",
    languageEnglish = "English",
    extractingTitle = "Extracting ZIP…",
    extractingProgressArchive = { current, total -> "Archive $current of $total" },
    extractingImagesFound = { count -> "$count ${if (count == 1) "image" else "images"} extracted" },
    cancel = "Cancel",
    confirm = "Confirm",
    delete = "Delete",
    share = "Share",
    saveToGallery = "Save to gallery",
    selectAll = "Select all",
    selectSection = "Select section",
    deselectAll = "Clear",
    selectedCount = { count -> "$count selected" },
    deleteSection = "Delete section",
    deleteSectionConfirmTitle = { name -> "Delete “$name”?" },
    deleteSectionConfirmBody = { count ->
        "This permanently removes all $count extracted images in this section from the app. Your original ZIP file stays untouched."
    },
    deleteImagesConfirmTitle = { count ->
        "Delete $count ${if (count == 1) "image" else "images"}?"
    },
    deleteImagesConfirmBody = "Selected images will be permanently removed from app storage. Your original ZIP files stay untouched.",
    saveSectionToGallery = "Save section to gallery",
    shareSection = "Share section",
    moreOptions = "More options",
    close = "Close",
    imageInfo = "Image details",
    infoFileName = "File name",
    infoPath = "Path inside ZIP",
    infoSize = "Size",
    infoSection = "Section",
    infoDimensions = "Dimensions",
    viewerHint = "Pinch or double-tap to zoom",
    downloadsSheetTitle = "ZIP files in Downloads",
    downloadsPickFolder = "Choose Downloads folder",
    downloadsChangeFolder = "Change folder",
    downloadsRescan = "Rescan",
    downloadsEmptyGranted = "No ZIP files found in the selected folder.",
    downloadsPermissionNote = "Using Android Scoped Storage, select your Downloads folder once so Zip Gallery can list ZIP files cleanly.",
    downloadsAlreadyImported = "Already imported",
    downloadsImportSelected = { count -> "Import ($count)" },
    downloadsScanning = "Scanning folder…",
    importCompleteSummary = { archives, images, empty, failed ->
        buildString {
            if (archives > 0) {
                append("Imported $images ${if (images == 1) "image" else "images"} from $archives ZIP ${if (archives == 1) "file" else "files"}.")
            }
            if (empty > 0) {
                if (isNotEmpty()) append(" ")
                append("$empty had no images.")
            }
            if (failed > 0) {
                if (isNotEmpty()) append(" ")
                append("$failed failed.")
            }
            if (isEmpty()) append("No ZIP archives could be imported.")
        }
    },
    savedSummary = { saved, failed ->
        if (failed == 0) {
            "Saved $saved ${if (saved == 1) "image" else "images"} to Pictures/Zip Gallery."
        } else {
            "Saved $saved ${if (saved == 1) "image" else "images"}, $failed failed."
        }
    },
    deletedImagesSummary = { count ->
        "Deleted $count ${if (count == 1) "image" else "images"}."
    },
    deletedSectionSummary = { name -> "Deleted section “$name”." },
    noImagesToSave = "No images available to save.",
    noImagesToShare = "No images available to share.",
    storagePermissionNeeded = "Storage permission is required to save images on this Android version.",
    shareChooserTitle = "Share images",
    importMenuTitle = "Import ZIP files",
    pickFromFiles = "Pick ZIPs from storage",
    expandSection = "Expand",
    collapseSection = "Collapse",
    savingProgress = "Saving to gallery…",
    sectionLabel = "Section",
)

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.BENGALI -> bengaliStrings()
    AppLanguage.ENGLISH -> englishStrings()
}

val LocalAppStrings = compositionLocalOf { bengaliStrings() }
