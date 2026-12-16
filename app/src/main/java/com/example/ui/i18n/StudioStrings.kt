package com.example.ui.i18n

import com.example.data.model.AppUiLanguage

data class StudioVoiceAndManualStrings(
    val importSubtitleTitle: String,
    val importSubtitleHint: String,
    val importSubtitleAction: String,
    val subtitleAttachedFormat: String,
    val subtitleOffsetLabel: String,
    val subtitleResetOffset: String,
    val subtitleChapterSyncReady: String,
    val subtitlePreviewLabel: String,
    val subtitleImportedToastFormat: String,
    val subtitleRemoveAction: String,
    val subtitleReplaceAction: String,
    val voicePreviewAction: String,
    val voiceStopPreviewAction: String,
    val voicePreviewPlayingLabel: String,
    val voicePreviewSourceCustom: String,
    val voicePreviewSourceScript: String,
    val voicePreviewSourceSample: String,
    val voiceUseSampleChip: String,
    val voiceUseLiveTextChip: String,
    val voiceBurmeseClarityBadge: String,
    val manualOpenAiButton: String,
    val manualOpenAiCaption: String,
    val manualCopyPromptButton: String,
    val manualPasteAnswerButton: String,
    val manualAnswerInputHint: String,
    val manualApplyAnswerButton: String,
    val manualPromptCopiedToast: String,
    val manualAnswerAppliedToastFormat: String,
    val manualAnswerEmptyToast: String,
    val previousAnswerPartsFormat: String,
    val analyzingSpeakersNotice: String,
    val promptSubtitlesReadyFormat: String,
    val promptScenesReadyFormat: String,
    val promptSpeakersDetectedFormat: String,
    val promptSpeakersCountOnlyFormat: String,
    val engineSelectorTitle: String,
    val engineActiveBadge: String,
    val engineHmaTitle: String,
    val engineHmaTag: String,
    val engineHmaDesc: String,
    val engineGeminiTitle: String,
    val engineGeminiTag: String,
    val engineGeminiDesc: String,
    val engineWorkflowChips: String,
    val engineSwitchedToastFormat: String,
    val engineSwitcherTooltip: String,
    val voiceFreeBadge: String,
    val voiceQuotaFallbackNoticeFormat: String,
    val voiceOfflineFallbackNoticeFormat: String,
    val engineDefaultVoiceTitle: String,
    val engineDefaultVoiceDesc: String,
    val voiceQuickMaleChip: String,
    val voiceQuickFemaleChip: String,
    val voiceMoreVoicesChip: String,
    val voiceSpeedSliderTitle: String,
    val voiceSpeedResetLabel: String,
    val linkErrorUnsupported: String,
    val unsupportedLinkBannerHint: String,
    val sheetDirectEditorToggle: String,
    val voiceResetAllAction: String,
    val voiceRegenerateLineAction: String,
    val voicePlayAllSequence: String,
    val voiceStopSequence: String,
    val voiceSaveCombinedWav: String,
    val voiceCombinedWavToast: String,
    val voicePreparingWavStatus: String,
    val voiceDurationSummaryFormat: String,
    val voiceExceedsVideoHint: String,
    val voiceLinesPreservedToastFormat: String,
    val refineSuccessToastFormat: String,
    val refineSuccessSimpleToast: String,
    val savedVoicesRestoredFormat: String
)

data class StudioEditorAndExportStrings(
    val openEditorRoomButton: String,
    val allVoicesReadyFormat: String,
    val editorTipInstruction: String,
    val editorAudioSpeedTag: String,
    val editorVideoSpeedTag: String,
    val editorClipInspectorTitle: String,
    val editorClipTextLabel: String,
    val editorVoiceSpeedLabel: String,
    val editorVideoSpeedLabel: String,
    val editorMuteClipLabel: String,
    val editorSplitClipButton: String,
    val editorRemoveClipButton: String,
    val editorExportTitle: String,
    val editorExportingStatus: String,
    val editorExportDoneToast: String,
    val editorSettingsTitle: String,
    val editorResolutionLabel: String,
    val editorBurnCaptionsLabel: String,
    val editorKeepOrigAudioLabel: String,
    val exportRenderingTitle: String,
    val exportLocationDetailsToggle: String,
    val exportBackgroundHint: String,
    val exportPauseButton: String,
    val exportCancelButton: String,
    val exportReadyTitle: String,
    val exportReadyBody: String,
    val exportStatsFormat: String,
    val exportShareButton: String,
    val exportDoneButton: String,
    val exportedStorageFormat: String,
    val recapFairUseButton: String,
    val savedToGalleryToast: String,
    val fairUseSheetTitle: String,
    val fairUseLoadingStatus: String,
    val fairUseTitleLabel: String,
    val fairUseHashtagsLabel: String,
    val fairUseHookLabel: String,
    val fairUseDisclaimerLabel: String,
    val fairUseCopyAll: String,
    val fairUseCopiedToast: String,
    val fairUseRegenerate: String,
    val exportedScriptsSection: String,
    val profileTitle: String,
    val profileSubtitle: String,
    val closeLabel: String,
    val pasteFromClipboardAction: String,
    val clipboardDetectedPrefix: String,
    val clipboardTapToDownload: String,
    val resolvingLinkStatus: String,
    val downloadingVideoStatus: String,
    val savingDownloadedGalleryStatus: String,
    val downloadedAndStudioToast: String,
    val cancelDownloadButton: String,
    val linkErrorInvalid: String,
    val linkErrorPrivate: String,
    val linkErrorTooLarge: String,
    val linkErrorNetwork: String,
    // Step 4: Subtitles & Timeline Sync
    val editorCaptionStyleLabel: String,
    val editorCaptionPosLabel: String,
    val editorCaptionSizeLabel: String,
    val editorAutoSyncButton: String,
    val editorSyncedStatusFormat: String,
    val editorDriftWarningFormat: String,
    val editorAutoSyncedToastFormat: String,
    val editorSubtitlesSyncedToastFormat: String,
    val editorAutoGenSubtitlesButton: String,
    val editorSceneTrimLabel: String,
    val editorMatchSceneToVoiceButton: String,
    val editorClipDriftOkLabel: String,
    val editorClipDriftWarnFormat: String,
    val editTabSubtitlesTitle: String,
    val editTabSubtitlesSummaryFormat: String,
    val editTabSubtitlesMissingHint: String,
    val editorExportSrtAction: String,
    // Advanced Caption Customization Studio
    val editorCaptionStudioTitle: String,
    val editorCaptionButtonLabel: String,
    val editorCaptionPresetsLabel: String,
    val editorCaptionFontLabel: String,
    val editorCaptionTextColorLabel: String,
    val editorCaptionOutlineLabel: String,
    val editorCaptionOutlineThicknessLabel: String,
    val editorCaptionOutlineColorLabel: String,
    val editorCaptionBoxLabel: String,
    val editorCaptionBoxShapeLabel: String,
    val editorCaptionBoxColorLabel: String,
    val editorCaptionBoxOpacityLabel: String,
    val editorCaptionResetDefault: String,
    val editorCaptionApplyButton: String,
    val editorCaptionLivePreviewTag: String,
    val editorCaptionSampleText: String,
    val editorCaptionOutlineOffLabel: String,
    val editorCaptionCustomizeLink: String,
    val savedProjectVideoMissingNotice: String,
    val exportFloatingReopenLabel: String,
    val exportFloatingOpenExportedLabel: String,
    val exportFloatingErrorLabel: String,
    val exportSwitchGuardTitle: String,
    val exportSwitchGuardBody: String,
    val exportSwitchGuardConfirm: String,
    val exportSwitchGuardKeep: String
)

data class StudioStylingSheetStrings(
    val toggleShowLabel: String,
    val toggleOffLabel: String,
    val toggleOnLabel: String,
    val customColorLabel: String,
    val captionBgNone: String,
    val captionBgSoft: String,
    val captionBgFull: String,
    val captionOutlineShort: String,
    val posTopShort: String,
    val posMidShort: String,
    val posBottomShort: String,
    val sizeSmallShort: String,
    val sizeMediumShort: String,
    val sizeLargeShort: String,
    val titleTextLabel: String,
    val titleTextPlaceholder: String,
    val titleBgLabel: String,
    val titleDragHint: String,
    val logoLabel: String,
    val logoReplaceAction: String,
    val logoSizeLabel: String,
    val logoOpacityLabel: String,
    val logoPositionLabel: String,
    val logoDragHint: String,
    val logoWatermarkLabel: String,
    val logoWatermarkHint: String,
    val videoRatioLabel: String,
    val videoScaleLabel: String,
    val videoMirrorLabel: String,
    val videoMirrorHint: String,
    val videoBlurBoxLabel: String,
    val videoBlurBoxHint: String,
    val videoRemoveUnusedLabel: String,
    val videoRemoveUnusedSummaryFormat: String,
    val videoRemoveUnusedNoGaps: String,
    val videoRemoveUnusedHint: String,
    val frameThicknessLabel: String,
    val frameHint: String,
    val colorIntensityLabel: String,
    val colorFilterHint: String
)

data class StudioProfileAuthStrings(
    val profileGuestTitle: String,
    val profileGuestBody: String,
    val profileSignInGoogleButton: String,
    val profileSigningInLabel: String,
    val profileSignedInBadge: String,
    val profileSyncingStatus: String,
    val profileSyncedStatusFormat: String,
    val profileSyncNowButton: String,
    val profileSignOutButton: String,
    val profileSignInCancelledHint: String,
    val privacyCardTitle: String,
    val privacyCardSummary: String,
    val privacyViewDetailsButton: String,
    val privacySheetTitle: String,
    val privacySheetSubtitle: String,
    val privacyGoogleTitle: String,
    val privacyGoogleBody: String,
    val privacyAiTitle: String,
    val privacyAiBody: String,
    val privacyLocalTitle: String,
    val privacyLocalBody: String,
    val privacyLinkTitle: String,
    val privacyLinkBody: String,
    val deleteCloudButton: String,
    val deletingCloudLabel: String,
    val deleteCloudConfirmTitle: String,
    val deleteCloudConfirmBody: String,
    val deleteCloudConfirmAction: String,
    val deleteCloudCancelAction: String,
    val deleteCloudSuccessToast: String,
    val deleteCloudPartialReauthToast: String,
    val linkOwnershipHint: String
)

data class StudioStrings(
    val tabVideo: String,
    val tabAudio: String,
    val tabExported: String,
    val tabEngine: String,
    val tabHelp: String,
    val handleBadge: String,
    val pasteLinkHint: String,
    val emptyVideoTitle: String,
    val emptyVideoTip: String,
    val pickFromFolder: String,
    val generateRecapCta: String,
    val changeVideo: String,
    val directVideoBadge: String,
    val keyframeModeBadge: String,
    val preparingMediaStatus: String,
    val retryButton: String,
    val banner1Title: String,
    val banner1Subtitle: String,
    val banner2Title: String,
    val banner2Subtitle: String,
    val banner3Title: String,
    val banner3Subtitle: String,
    // Audio tab
    val speedLabel: String,
    val audioEmptyMessage: String,
    val burmeseTextPlaceholder: String,
    val useActiveRecapChip: String,
    val viewRecapScriptChip: String,
    val generatingVoiceStatus: String,
    val exportWavButton: String,
    val exportedWavToast: String,
    val openingHookLabel: String,
    val sceneBeatsLabel: String,
    val closingCtaLabel: String,
    val copyScriptButton: String,
    val copiedScriptToast: String,
    val refineTitle: String,
    val refinePlaceholder: String,
    val refineQuickPunchy: String,
    val refineQuickBurmese: String,
    val refineQuickShorter: String,
    val refineApplyButton: String,
    // Exported tab
    val exportedTitle: String,
    val filterAll: String,
    val emptyExportedMessage: String,
    val scriptTabLabel: String,
    val subtitlesTabLabel: String,
    val copySrtButton: String,
    val exportSrtButton: String,
    val copiedSrtToast: String,
    val exportedSrtToast: String,
    val beatsUnit: String,
    val cuesUnit: String,
    val goToVideoTab: String,
    // Engine & Help
    val engineTitle: String,
    val engineSubtitle: String,
    val outputLanguageTitle: String,
    val toneTitle: String,
    val lengthTitle: String,
    val directorFocusLabel: String,
    val directorFocusPlaceholder: String,
    val uiLanguageTitle: String,
    val aiModelInfoTitle: String,
    val helpTitle: String,
    val helpSubtitle: String,
    val helpHeroTitle: String,
    val helpHeroAllWatched: String,
    val helpHeroProgressPrefix: String,
    val helpStepVideoTitle: String,
    val helpStepVideoDesc: String,
    val helpStepScriptTitle: String,
    val helpStepScriptDesc: String,
    val helpStepVoicesTitle: String,
    val helpStepVoicesDesc: String,
    val helpStepEditTitle: String,
    val helpStepEditDesc: String,
    val helpStepExportTitle: String,
    val helpStepExportDesc: String,
    val helpMarkDone: String,
    val helpDoneBadge: String,
    val helpOpenVideoTab: String,
    val helpOpenAudioTab: String,
    val helpOpenEngineTab: String,
    val helpOpenExportedTab: String,
    val openStudioButton: String,
    val sheetScriptTab: String,
    val sheetVoicesTab: String,
    val sheetEditTab: String,
    val sheetPartsSuffix: String,
    val sheetStyleLabel: String,
    val sheetReadyPromptNotice: String,
    val sheetAudioScenesReadyNotice: String,
    val sheetReadyNoticeDetail: String,
    val sheetAutoScriptButton: String,
    val sheetStopButton: String,
    val sheetKeepOpenNote: String,
    val sheetManualLabel: String,
    val sheetAutoHelperCaption: String,
    val sheetManualPromptLabel: String,
    val sheetManualHookLabel: String,
    val sheetManualBodyLabel: String,
    val sheetSaveManualButton: String,
    val sheetSavedManualToast: String,
    val sheetSendToVoicesButton: String,
    val voiceBatchGenerateAll: String,
    val voiceBatchResumeFormat: String,
    val chapterProgressBadgeFormat: String,
    val longMovieAutoDetectedFormat: String,
    val voiceLinesUnit: String,
    val voiceRemainingLabel: String,
    val voicePickerTitle: String,
    val voiceLiteTierTitle: String,
    val voiceLiteTierDesc: String,
    val voiceStandardTierTitle: String,
    val voiceStandardTierDesc: String,
    val voiceEditLinesTitle: String,
    val voiceNoLinesYet: String,
    // Grouped sub-tables to stay well below Dalvik/JVM 255-parameter constructor limit
    private val voiceAndManual: StudioVoiceAndManualStrings,
    private val editorAndExport: StudioEditorAndExportStrings,
    private val stylingSheet: StudioStylingSheetStrings,
    private val profileAuth: StudioProfileAuthStrings
) {
    val importSubtitleTitle: String get() = voiceAndManual.importSubtitleTitle
    val importSubtitleHint: String get() = voiceAndManual.importSubtitleHint
    val importSubtitleAction: String get() = voiceAndManual.importSubtitleAction
    val subtitleAttachedFormat: String get() = voiceAndManual.subtitleAttachedFormat
    val subtitleOffsetLabel: String get() = voiceAndManual.subtitleOffsetLabel
    val subtitleResetOffset: String get() = voiceAndManual.subtitleResetOffset
    val subtitleChapterSyncReady: String get() = voiceAndManual.subtitleChapterSyncReady
    val subtitlePreviewLabel: String get() = voiceAndManual.subtitlePreviewLabel
    val subtitleImportedToastFormat: String get() = voiceAndManual.subtitleImportedToastFormat
    val subtitleRemoveAction: String get() = voiceAndManual.subtitleRemoveAction
    val subtitleReplaceAction: String get() = voiceAndManual.subtitleReplaceAction
    val voicePreviewAction: String get() = voiceAndManual.voicePreviewAction
    val voiceStopPreviewAction: String get() = voiceAndManual.voiceStopPreviewAction
    val voicePreviewPlayingLabel: String get() = voiceAndManual.voicePreviewPlayingLabel
    val voicePreviewSourceCustom: String get() = voiceAndManual.voicePreviewSourceCustom
    val voicePreviewSourceScript: String get() = voiceAndManual.voicePreviewSourceScript
    val voicePreviewSourceSample: String get() = voiceAndManual.voicePreviewSourceSample
    val voiceUseSampleChip: String get() = voiceAndManual.voiceUseSampleChip
    val voiceUseLiveTextChip: String get() = voiceAndManual.voiceUseLiveTextChip
    val voiceBurmeseClarityBadge: String get() = voiceAndManual.voiceBurmeseClarityBadge
    val manualOpenAiButton: String get() = voiceAndManual.manualOpenAiButton
    val manualOpenAiCaption: String get() = voiceAndManual.manualOpenAiCaption
    val manualCopyPromptButton: String get() = voiceAndManual.manualCopyPromptButton
    val manualPasteAnswerButton: String get() = voiceAndManual.manualPasteAnswerButton
    val manualAnswerInputHint: String get() = voiceAndManual.manualAnswerInputHint
    val manualApplyAnswerButton: String get() = voiceAndManual.manualApplyAnswerButton
    val manualPromptCopiedToast: String get() = voiceAndManual.manualPromptCopiedToast
    val manualAnswerAppliedToastFormat: String get() = voiceAndManual.manualAnswerAppliedToastFormat
    val manualAnswerEmptyToast: String get() = voiceAndManual.manualAnswerEmptyToast
    val previousAnswerPartsFormat: String get() = voiceAndManual.previousAnswerPartsFormat
    val analyzingSpeakersNotice: String get() = voiceAndManual.analyzingSpeakersNotice
    val promptSubtitlesReadyFormat: String get() = voiceAndManual.promptSubtitlesReadyFormat
    val promptScenesReadyFormat: String get() = voiceAndManual.promptScenesReadyFormat
    val promptSpeakersDetectedFormat: String get() = voiceAndManual.promptSpeakersDetectedFormat
    val promptSpeakersCountOnlyFormat: String get() = voiceAndManual.promptSpeakersCountOnlyFormat
    val engineSelectorTitle: String get() = voiceAndManual.engineSelectorTitle
    val engineActiveBadge: String get() = voiceAndManual.engineActiveBadge
    val engineHmaTitle: String get() = voiceAndManual.engineHmaTitle
    val engineHmaTag: String get() = voiceAndManual.engineHmaTag
    val engineHmaDesc: String get() = voiceAndManual.engineHmaDesc
    val engineGeminiTitle: String get() = voiceAndManual.engineGeminiTitle
    val engineGeminiTag: String get() = voiceAndManual.engineGeminiTag
    val engineGeminiDesc: String get() = voiceAndManual.engineGeminiDesc
    val engineWorkflowChips: String get() = voiceAndManual.engineWorkflowChips
    val engineSwitchedToastFormat: String get() = voiceAndManual.engineSwitchedToastFormat
    val engineSwitcherTooltip: String get() = voiceAndManual.engineSwitcherTooltip
    val voiceFreeBadge: String get() = voiceAndManual.voiceFreeBadge
    val voiceQuotaFallbackNoticeFormat: String get() = voiceAndManual.voiceQuotaFallbackNoticeFormat
    val voiceOfflineFallbackNoticeFormat: String get() = voiceAndManual.voiceOfflineFallbackNoticeFormat
    val engineDefaultVoiceTitle: String get() = voiceAndManual.engineDefaultVoiceTitle
    val engineDefaultVoiceDesc: String get() = voiceAndManual.engineDefaultVoiceDesc
    val voiceQuickMaleChip: String get() = voiceAndManual.voiceQuickMaleChip
    val voiceQuickFemaleChip: String get() = voiceAndManual.voiceQuickFemaleChip
    val voiceMoreVoicesChip: String get() = voiceAndManual.voiceMoreVoicesChip
    val voiceSpeedSliderTitle: String get() = voiceAndManual.voiceSpeedSliderTitle
    val voiceSpeedResetLabel: String get() = voiceAndManual.voiceSpeedResetLabel
    val linkErrorUnsupported: String get() = voiceAndManual.linkErrorUnsupported
    val unsupportedLinkBannerHint: String get() = voiceAndManual.unsupportedLinkBannerHint
    val sheetDirectEditorToggle: String get() = voiceAndManual.sheetDirectEditorToggle
    val voiceResetAllAction: String get() = voiceAndManual.voiceResetAllAction
    val voiceRegenerateLineAction: String get() = voiceAndManual.voiceRegenerateLineAction
    val voicePlayAllSequence: String get() = voiceAndManual.voicePlayAllSequence
    val voiceStopSequence: String get() = voiceAndManual.voiceStopSequence
    val voiceSaveCombinedWav: String get() = voiceAndManual.voiceSaveCombinedWav
    val voiceCombinedWavToast: String get() = voiceAndManual.voiceCombinedWavToast
    val voicePreparingWavStatus: String get() = voiceAndManual.voicePreparingWavStatus
    val voiceDurationSummaryFormat: String get() = voiceAndManual.voiceDurationSummaryFormat
    val voiceExceedsVideoHint: String get() = voiceAndManual.voiceExceedsVideoHint
    val voiceLinesPreservedToastFormat: String get() = voiceAndManual.voiceLinesPreservedToastFormat
    val refineSuccessToastFormat: String get() = voiceAndManual.refineSuccessToastFormat
    val refineSuccessSimpleToast: String get() = voiceAndManual.refineSuccessSimpleToast
    val savedVoicesRestoredFormat: String get() = voiceAndManual.savedVoicesRestoredFormat

    val openEditorRoomButton: String get() = editorAndExport.openEditorRoomButton
    val allVoicesReadyFormat: String get() = editorAndExport.allVoicesReadyFormat
    val editorTipInstruction: String get() = editorAndExport.editorTipInstruction
    val editorAudioSpeedTag: String get() = editorAndExport.editorAudioSpeedTag
    val editorVideoSpeedTag: String get() = editorAndExport.editorVideoSpeedTag
    val editorClipInspectorTitle: String get() = editorAndExport.editorClipInspectorTitle
    val editorClipTextLabel: String get() = editorAndExport.editorClipTextLabel
    val editorVoiceSpeedLabel: String get() = editorAndExport.editorVoiceSpeedLabel
    val editorVideoSpeedLabel: String get() = editorAndExport.editorVideoSpeedLabel
    val editorMuteClipLabel: String get() = editorAndExport.editorMuteClipLabel
    val editorSplitClipButton: String get() = editorAndExport.editorSplitClipButton
    val editorRemoveClipButton: String get() = editorAndExport.editorRemoveClipButton
    val editorExportTitle: String get() = editorAndExport.editorExportTitle
    val editorExportingStatus: String get() = editorAndExport.editorExportingStatus
    val editorExportDoneToast: String get() = editorAndExport.editorExportDoneToast
    val editorSettingsTitle: String get() = editorAndExport.editorSettingsTitle
    val editorResolutionLabel: String get() = editorAndExport.editorResolutionLabel
    val editorBurnCaptionsLabel: String get() = editorAndExport.editorBurnCaptionsLabel
    val editorKeepOrigAudioLabel: String get() = editorAndExport.editorKeepOrigAudioLabel
    val exportRenderingTitle: String get() = editorAndExport.exportRenderingTitle
    val exportLocationDetailsToggle: String get() = editorAndExport.exportLocationDetailsToggle
    val exportBackgroundHint: String get() = editorAndExport.exportBackgroundHint
    val exportPauseButton: String get() = editorAndExport.exportPauseButton
    val exportCancelButton: String get() = editorAndExport.exportCancelButton
    val exportReadyTitle: String get() = editorAndExport.exportReadyTitle
    val exportReadyBody: String get() = editorAndExport.exportReadyBody
    val exportStatsFormat: String get() = editorAndExport.exportStatsFormat
    val exportShareButton: String get() = editorAndExport.exportShareButton
    val exportDoneButton: String get() = editorAndExport.exportDoneButton
    val exportedStorageFormat: String get() = editorAndExport.exportedStorageFormat
    val recapFairUseButton: String get() = editorAndExport.recapFairUseButton
    val savedToGalleryToast: String get() = editorAndExport.savedToGalleryToast
    val fairUseSheetTitle: String get() = editorAndExport.fairUseSheetTitle
    val fairUseLoadingStatus: String get() = editorAndExport.fairUseLoadingStatus
    val fairUseTitleLabel: String get() = editorAndExport.fairUseTitleLabel
    val fairUseHashtagsLabel: String get() = editorAndExport.fairUseHashtagsLabel
    val fairUseHookLabel: String get() = editorAndExport.fairUseHookLabel
    val fairUseDisclaimerLabel: String get() = editorAndExport.fairUseDisclaimerLabel
    val fairUseCopyAll: String get() = editorAndExport.fairUseCopyAll
    val fairUseCopiedToast: String get() = editorAndExport.fairUseCopiedToast
    val fairUseRegenerate: String get() = editorAndExport.fairUseRegenerate
    val exportedScriptsSection: String get() = editorAndExport.exportedScriptsSection
    val profileTitle: String get() = editorAndExport.profileTitle
    val profileSubtitle: String get() = editorAndExport.profileSubtitle
    val closeLabel: String get() = editorAndExport.closeLabel
    val pasteFromClipboardAction: String get() = editorAndExport.pasteFromClipboardAction
    val clipboardDetectedPrefix: String get() = editorAndExport.clipboardDetectedPrefix
    val clipboardTapToDownload: String get() = editorAndExport.clipboardTapToDownload
    val resolvingLinkStatus: String get() = editorAndExport.resolvingLinkStatus
    val downloadingVideoStatus: String get() = editorAndExport.downloadingVideoStatus
    val savingDownloadedGalleryStatus: String get() = editorAndExport.savingDownloadedGalleryStatus
    val downloadedAndStudioToast: String get() = editorAndExport.downloadedAndStudioToast
    val cancelDownloadButton: String get() = editorAndExport.cancelDownloadButton
    val linkErrorInvalid: String get() = editorAndExport.linkErrorInvalid
    val linkErrorPrivate: String get() = editorAndExport.linkErrorPrivate
    val linkErrorTooLarge: String get() = editorAndExport.linkErrorTooLarge
    val linkErrorNetwork: String get() = editorAndExport.linkErrorNetwork
    val editorCaptionStyleLabel: String get() = editorAndExport.editorCaptionStyleLabel
    val editorCaptionPosLabel: String get() = editorAndExport.editorCaptionPosLabel
    val editorCaptionSizeLabel: String get() = editorAndExport.editorCaptionSizeLabel
    val editorAutoSyncButton: String get() = editorAndExport.editorAutoSyncButton
    val editorSyncedStatusFormat: String get() = editorAndExport.editorSyncedStatusFormat
    val editorDriftWarningFormat: String get() = editorAndExport.editorDriftWarningFormat
    val editorAutoSyncedToastFormat: String get() = editorAndExport.editorAutoSyncedToastFormat
    val editorSubtitlesSyncedToastFormat: String get() = editorAndExport.editorSubtitlesSyncedToastFormat
    val editorAutoGenSubtitlesButton: String get() = editorAndExport.editorAutoGenSubtitlesButton
    val editorSceneTrimLabel: String get() = editorAndExport.editorSceneTrimLabel
    val editorMatchSceneToVoiceButton: String get() = editorAndExport.editorMatchSceneToVoiceButton
    val editorClipDriftOkLabel: String get() = editorAndExport.editorClipDriftOkLabel
    val editorClipDriftWarnFormat: String get() = editorAndExport.editorClipDriftWarnFormat
    val editTabSubtitlesTitle: String get() = editorAndExport.editTabSubtitlesTitle
    val editTabSubtitlesSummaryFormat: String get() = editorAndExport.editTabSubtitlesSummaryFormat
    val editTabSubtitlesMissingHint: String get() = editorAndExport.editTabSubtitlesMissingHint
    val editorExportSrtAction: String get() = editorAndExport.editorExportSrtAction
    val editorCaptionStudioTitle: String get() = editorAndExport.editorCaptionStudioTitle
    val editorCaptionButtonLabel: String get() = editorAndExport.editorCaptionButtonLabel
    val editorCaptionPresetsLabel: String get() = editorAndExport.editorCaptionPresetsLabel
    val editorCaptionFontLabel: String get() = editorAndExport.editorCaptionFontLabel
    val editorCaptionTextColorLabel: String get() = editorAndExport.editorCaptionTextColorLabel
    val editorCaptionOutlineLabel: String get() = editorAndExport.editorCaptionOutlineLabel
    val editorCaptionOutlineThicknessLabel: String get() = editorAndExport.editorCaptionOutlineThicknessLabel
    val editorCaptionOutlineColorLabel: String get() = editorAndExport.editorCaptionOutlineColorLabel
    val editorCaptionBoxLabel: String get() = editorAndExport.editorCaptionBoxLabel
    val editorCaptionBoxShapeLabel: String get() = editorAndExport.editorCaptionBoxShapeLabel
    val editorCaptionBoxColorLabel: String get() = editorAndExport.editorCaptionBoxColorLabel
    val editorCaptionBoxOpacityLabel: String get() = editorAndExport.editorCaptionBoxOpacityLabel
    val editorCaptionResetDefault: String get() = editorAndExport.editorCaptionResetDefault
    val editorCaptionApplyButton: String get() = editorAndExport.editorCaptionApplyButton
    val editorCaptionLivePreviewTag: String get() = editorAndExport.editorCaptionLivePreviewTag
    val editorCaptionSampleText: String get() = editorAndExport.editorCaptionSampleText
    val editorCaptionOutlineOffLabel: String get() = editorAndExport.editorCaptionOutlineOffLabel
    val editorCaptionCustomizeLink: String get() = editorAndExport.editorCaptionCustomizeLink
    val savedProjectVideoMissingNotice: String get() = editorAndExport.savedProjectVideoMissingNotice
    val exportFloatingReopenLabel: String get() = editorAndExport.exportFloatingReopenLabel
    val exportFloatingOpenExportedLabel: String get() = editorAndExport.exportFloatingOpenExportedLabel
    val exportFloatingErrorLabel: String get() = editorAndExport.exportFloatingErrorLabel
    val exportSwitchGuardTitle: String get() = editorAndExport.exportSwitchGuardTitle
    val exportSwitchGuardBody: String get() = editorAndExport.exportSwitchGuardBody
    val exportSwitchGuardConfirm: String get() = editorAndExport.exportSwitchGuardConfirm
    val exportSwitchGuardKeep: String get() = editorAndExport.exportSwitchGuardKeep

    val toggleShowLabel: String get() = stylingSheet.toggleShowLabel
    val toggleOffLabel: String get() = stylingSheet.toggleOffLabel
    val toggleOnLabel: String get() = stylingSheet.toggleOnLabel
    val customColorLabel: String get() = stylingSheet.customColorLabel
    val captionBgNone: String get() = stylingSheet.captionBgNone
    val captionBgSoft: String get() = stylingSheet.captionBgSoft
    val captionBgFull: String get() = stylingSheet.captionBgFull
    val captionOutlineShort: String get() = stylingSheet.captionOutlineShort
    val posTopShort: String get() = stylingSheet.posTopShort
    val posMidShort: String get() = stylingSheet.posMidShort
    val posBottomShort: String get() = stylingSheet.posBottomShort
    val sizeSmallShort: String get() = stylingSheet.sizeSmallShort
    val sizeMediumShort: String get() = stylingSheet.sizeMediumShort
    val sizeLargeShort: String get() = stylingSheet.sizeLargeShort
    val titleTextLabel: String get() = stylingSheet.titleTextLabel
    val titleTextPlaceholder: String get() = stylingSheet.titleTextPlaceholder
    val titleBgLabel: String get() = stylingSheet.titleBgLabel
    val titleDragHint: String get() = stylingSheet.titleDragHint
    val logoLabel: String get() = stylingSheet.logoLabel
    val logoReplaceAction: String get() = stylingSheet.logoReplaceAction
    val logoSizeLabel: String get() = stylingSheet.logoSizeLabel
    val logoOpacityLabel: String get() = stylingSheet.logoOpacityLabel
    val logoPositionLabel: String get() = stylingSheet.logoPositionLabel
    val logoDragHint: String get() = stylingSheet.logoDragHint
    val logoWatermarkLabel: String get() = stylingSheet.logoWatermarkLabel
    val logoWatermarkHint: String get() = stylingSheet.logoWatermarkHint
    val videoRatioLabel: String get() = stylingSheet.videoRatioLabel
    val videoScaleLabel: String get() = stylingSheet.videoScaleLabel
    val videoMirrorLabel: String get() = stylingSheet.videoMirrorLabel
    val videoMirrorHint: String get() = stylingSheet.videoMirrorHint
    val videoBlurBoxLabel: String get() = stylingSheet.videoBlurBoxLabel
    val videoBlurBoxHint: String get() = stylingSheet.videoBlurBoxHint
    val videoRemoveUnusedLabel: String get() = stylingSheet.videoRemoveUnusedLabel
    val videoRemoveUnusedSummaryFormat: String get() = stylingSheet.videoRemoveUnusedSummaryFormat
    val videoRemoveUnusedNoGaps: String get() = stylingSheet.videoRemoveUnusedNoGaps
    val videoRemoveUnusedHint: String get() = stylingSheet.videoRemoveUnusedHint
    val frameThicknessLabel: String get() = stylingSheet.frameThicknessLabel
    val frameHint: String get() = stylingSheet.frameHint
    val colorIntensityLabel: String get() = stylingSheet.colorIntensityLabel
    val colorFilterHint: String get() = stylingSheet.colorFilterHint

    val profileGuestTitle: String get() = profileAuth.profileGuestTitle
    val profileGuestBody: String get() = profileAuth.profileGuestBody
    val profileSignInGoogleButton: String get() = profileAuth.profileSignInGoogleButton
    val profileSigningInLabel: String get() = profileAuth.profileSigningInLabel
    val profileSignedInBadge: String get() = profileAuth.profileSignedInBadge
    val profileSyncingStatus: String get() = profileAuth.profileSyncingStatus
    val profileSyncedStatusFormat: String get() = profileAuth.profileSyncedStatusFormat
    val profileSyncNowButton: String get() = profileAuth.profileSyncNowButton
    val profileSignOutButton: String get() = profileAuth.profileSignOutButton
    val profileSignInCancelledHint: String get() = profileAuth.profileSignInCancelledHint
    val privacyCardTitle: String get() = profileAuth.privacyCardTitle
    val privacyCardSummary: String get() = profileAuth.privacyCardSummary
    val privacyViewDetailsButton: String get() = profileAuth.privacyViewDetailsButton
    val privacySheetTitle: String get() = profileAuth.privacySheetTitle
    val privacySheetSubtitle: String get() = profileAuth.privacySheetSubtitle
    val privacyGoogleTitle: String get() = profileAuth.privacyGoogleTitle
    val privacyGoogleBody: String get() = profileAuth.privacyGoogleBody
    val privacyAiTitle: String get() = profileAuth.privacyAiTitle
    val privacyAiBody: String get() = profileAuth.privacyAiBody
    val privacyLocalTitle: String get() = profileAuth.privacyLocalTitle
    val privacyLocalBody: String get() = profileAuth.privacyLocalBody
    val privacyLinkTitle: String get() = profileAuth.privacyLinkTitle
    val privacyLinkBody: String get() = profileAuth.privacyLinkBody
    val deleteCloudButton: String get() = profileAuth.deleteCloudButton
    val deletingCloudLabel: String get() = profileAuth.deletingCloudLabel
    val deleteCloudConfirmTitle: String get() = profileAuth.deleteCloudConfirmTitle
    val deleteCloudConfirmBody: String get() = profileAuth.deleteCloudConfirmBody
    val deleteCloudConfirmAction: String get() = profileAuth.deleteCloudConfirmAction
    val deleteCloudCancelAction: String get() = profileAuth.deleteCloudCancelAction
    val deleteCloudSuccessToast: String get() = profileAuth.deleteCloudSuccessToast
    val deleteCloudPartialReauthToast: String get() = profileAuth.deleteCloudPartialReauthToast
    val linkOwnershipHint: String get() = profileAuth.linkOwnershipHint
}

private val BurmeseStringsCache: StudioStrings by lazy { buildBurmeseStrings() }
private val EnglishStringsCache: StudioStrings by lazy { buildEnglishStrings() }

fun studioStrings(lang: AppUiLanguage): StudioStrings = when (lang) {
    AppUiLanguage.BURMESE -> BurmeseStringsCache
    AppUiLanguage.ENGLISH -> EnglishStringsCache
}

private fun buildBurmeseVoiceAndManualStrings() = StudioVoiceAndManualStrings(
    importSubtitleTitle = "SRT / VUB စာတန်းဖိုင် ထည့်မည်",
    importSubtitleHint = "ဇာတ်လမ်းရှည် အခန်းလိုက် စကားပြောများနှင့် အလိုအလျောက် ချိန်ကိုက်ပေးမည်",
    importSubtitleAction = "ဖိုင်ရွေးမည်",
    subtitleAttachedFormat = "%s · စာတန်း %d ကြောင်း (%s အထိ)",
    subtitleOffsetLabel = "အချိန် ချိန်ညှိမှု",
    subtitleResetOffset = "0s ပြန်ထား",
    subtitleChapterSyncReady = "အခန်းလိုက် AI ဇာတ်ညွှန်းထဲ စကားပြောများ ပေါင်းထည့်ပေးပါမည်",
    subtitlePreviewLabel = "ချိန်ကိုက် နမူနာ",
    subtitleImportedToastFormat = "%s (%d ကြောင်း) ချိတ်ဆက်ပြီးပါပြီ",
    subtitleRemoveAction = "ဖယ်မည်",
    subtitleReplaceAction = "ပြောင်းမည်",
    voicePreviewAction = "Preview နားထောင်",
    voiceStopPreviewAction = "Preview ရပ်",
    voicePreviewPlayingLabel = "နားထောင်နေသည်...",
    voicePreviewSourceCustom = "ရိုက်ထည့်ထားသော စာသားဖြင့် Preview နားထောင်နေသည်",
    voicePreviewSourceScript = "လက်ရှိ ဇာတ်ညွှန်းစာကြောင်းဖြင့် Preview နားထောင်နေသည်",
    voicePreviewSourceSample = "ကြည်လင်သော မြန်မာစံနမူနာအသံဖြင့် Preview နားထောင်နေသည်",
    voiceUseSampleChip = "စံနမူနာ",
    voiceUseLiveTextChip = "မိမိစာသား/ဇာတ်ညွှန်း",
    voiceBurmeseClarityBadge = "ကျယ်လောင် ကြည်လင် HD",
    manualOpenAiButton = "ChatGPT ဖွင့်ရန်",
    manualOpenAiCaption = "ChatGPT သို့မဟုတ် Gemini ကို ဒီမှာ ဖွင့်ပြီး prompt တစ်ခုချင်းစီကို ကိုယ်တိုင် ထည့်ပြီး ပို့ပါ။",
    manualCopyPromptButton = "Prompt ကူးရန်",
    manualPasteAnswerButton = "အဖြေ ပြန်ထည့်ရန်",
    manualAnswerInputHint = "သို့မဟုတ် အဖြေကို ဒီမှာ ထည့်ပါ",
    manualApplyAnswerButton = "အဖြေ ထည့်သွင်းမည်",
    manualPromptCopiedToast = "Prompt ကို ကူးယူပြီးပါပြီ",
    manualAnswerAppliedToastFormat = "အဖြေမှ အပိုင်း %d ခု ထည့်သွင်းပြီးပါပြီ",
    manualAnswerEmptyToast = "အဖြေ စာသား မတွေ့သေးပါ။ ChatGPT/Gemini အဖြေကို ကူးပြီး ထည့်ပါ။",
    previousAnswerPartsFormat = "ယခင် အဖြေမှ အပိုင်း %d ခု",
    analyzingSpeakersNotice = "အသံနှင့် ဇာတ်ကောင်များကို စစ်ဆေးနေသည်...",
    promptSubtitlesReadyFormat = "စာတန်း %d ကြောင်းလုံး prompt ထဲမှာ ပါသည် · 0:00-%s",
    promptScenesReadyFormat = "ဗီဒီယို အပိုင်း %d ခု prompt ထဲမှာ ပါသည် · 0:00-%s",
    promptSpeakersDetectedFormat = "အသံ %d သံ ကြားရသည် · ဘယ်သူက ဘယ်သူ့ကို ပြောသလဲ prompt ထဲတွင် ပါသည် · ယခုအထိ ဇာတ်ကောင်များ - %s",
    promptSpeakersCountOnlyFormat = "အသံ %d သံ ကြားရသည် · ဘယ်သူက ဘယ်သူ့ကို ပြောသလဲ prompt ထဲတွင် ပါသည်",
    engineSelectorTitle = "AI အင်ဂျင် စနစ် ရွေးချယ်ရန်",
    engineActiveBadge = "အသုံးပြုနေသည်",
    engineHmaTitle = "HMA AI အင်ဂျင်",
    engineHmaTag = "Burmese Recap Director",
    engineHmaDesc = "မြန်မာ Movie Recap အတွက် အထူးချိန်ညှိထားပြီး ဇာတ်ညွှန်း၊ ဇာတ်ကောင်အသံခွဲခြမ်းမှု၊ Fair Use နှင့် ကြည်လင်ပြတ်သားသော အသံ workflow အားလုံး ပါဝင်သည်။",
    engineGeminiTitle = "Gemini AI အင်ဂျင်",
    engineGeminiTag = "Multimodal Balanced",
    engineGeminiDesc = "သဘာဝကျပြီး ဘက်စုံမျှတသော ဗီဒီယိုခွဲခြမ်းစိတ်ဖြာမှု၊ ဇာတ်ညွှန်း၊ Fair Use နှင့် ချောမွေ့သော Studio အသံစနစ်။",
    engineWorkflowChips = "ဇာတ်ညွှန်း · ဇာတ်ကောင် · Fair Use · အသံ",
    engineSwitchedToastFormat = "%s သို့ ပြောင်းလဲပြီးပါပြီ",
    engineSwitcherTooltip = "AI အင်ဂျင် ပြောင်းရန်",
    voiceFreeBadge = "FREE",
    voiceQuotaFallbackNoticeFormat = "Gemini TTS quota ပြည့်သွားသဖြင့် %s (အခမဲ့) သို့ အလိုအလျောက် ပြောင်းပေးလိုက်ပါပြီ",
    voiceOfflineFallbackNoticeFormat = "အင်တာနက်မရှိသဖြင့် စက်ထဲရှိ %s Offline အသံဖြင့် ထုတ်ပေးလိုက်ပါပြီ",
    engineDefaultVoiceTitle = "မူလ အသံထုတ်စနစ် (အစကတည်းက ရွေးနိုင်သည်)",
    engineDefaultVoiceDesc = "Quota ကန့်သတ်ချက်မရှိဘဲ အခမဲ့ လူလတ်ပိုင်း ဇာတ်ကြောင်းပြော သီဟ (အမျိုးသား) သို့မဟုတ် နီလာ (အမျိုးသမီး) ကို စတင်အသုံးပြုနိုင်ပါသည်",
    voiceQuickMaleChip = "သီဟ (ဇာတ်ကြောင်း)",
    voiceQuickFemaleChip = "နီလာ (အမျိုးသမီး)",
    voiceMoreVoicesChip = "အသံအားလုံး",
    voiceSpeedSliderTitle = "စကားပြော အမြန်နှုန်း (0.5x – 2.0x)",
    voiceSpeedResetLabel = "ပုံမှန်",
    linkErrorUnsupported = "YouTube နှင့် ဤဝဘ်ဆိုက်လင့်ခ်များကို တိုက်ရိုက်ဒေါင်းမရနိုင်ပါ။ TikTok, FB, IG, .mp4 လင့်ခ် (သို့) ဖိုင်တွဲမှ ရွေးပေးပါ။",
    unsupportedLinkBannerHint = "YouTube လင့်ခ်ကို တိုက်ရိုက်ဒေါင်းမရနိုင်ပါ — TikTok, FB, IG, .mp4 သို့မဟုတ် ဖိုင်တွဲမှ ရွေးပါ။",
    sheetDirectEditorToggle = "ကိုယ်တိုင် ဇာတ်ညွှန်းရေး / ပြင်ဆင်ရန်",
    voiceResetAllAction = "အားလုံး ပြန်စမည်",
    voiceRegenerateLineAction = "ဤအပိုင်း ပြန်ထုတ်မည်",
    voicePlayAllSequence = "အစအဆုံး နားထောင်",
    voiceStopSequence = "ဖွင့်နေမှု ရပ်",
    voiceSaveCombinedWav = "ပေါင်းစည်း .WAV သိမ်း",
    voiceCombinedWavToast = "တွဲဆက်ထားသော .WAV အသံဖိုင် သိမ်းဆည်းပြီးပါပြီ",
    voicePreparingWavStatus = ".WAV အသံဖိုင် ပြင်ဆင်နေသည်...",
    voiceDurationSummaryFormat = "အသံ %s / ဗီဒီယို %s",
    voiceExceedsVideoHint = "အသံက ဗီဒီယိုထက် ပိုရှည်နေ၍ အမြန်နှုန်း မြှင့်နိုင်ပါသည်",
    voiceLinesPreservedToastFormat = "စာကြောင်းပြင်ဆင်ပြီး · မပြောင်းလဲသော %d ပိုင်း အသံကို ထိန်းသိမ်းထားပါသည်",
    refineSuccessToastFormat = "AI ဖြင့် ပြန်ပြင်ပြီး · မပြောင်းလဲသော %d ပိုင်း အသံကို ထိန်းသိမ်းထားပါသည်",
    refineSuccessSimpleToast = "AI ဖြင့် ဇာတ်ညွှန်း ပြန်ပြင်ပြီးပါပြီ",
    savedVoicesRestoredFormat = "သိမ်းထားသော အသံ %d ကြောင်း အလိုအလျောက် ချိတ်ဆက်ပြီးပါပြီ"
)

private fun buildBurmeseEditorAndExportStrings() = StudioEditorAndExportStrings(
    openEditorRoomButton = "တည်းဖြတ်ခန်း ဖွင့်ရန်",
    allVoicesReadyFormat = "အသံ %d ခုလုံး အသင့်ဖြစ်ပြီ",
    editorTipInstruction = "ခွဲရန်၊ အမြန်နှုန်းနှင့် အသံ ပြင်ရန် သို့မဟုတ် ဖယ်ရှားရန် အချိန်မျဉ်းပေါ်က ကလစ်ကို နှိပ်ပါ။",
    editorAudioSpeedTag = "အသံ",
    editorVideoSpeedTag = "ပုံ",
    editorClipInspectorTitle = "ကလစ် ပြင်ဆင်ရန်",
    editorClipTextLabel = "စာတန်း / စာကြောင်း",
    editorVoiceSpeedLabel = "အသံ အမြန်နှုန်း",
    editorVideoSpeedLabel = "ဗီဒီယို အမြန်နှုန်း",
    editorMuteClipLabel = "ဤအပိုင်း အသံပိတ်မည်",
    editorSplitClipButton = "၂ ပိုင်း ခွဲမည်",
    editorRemoveClipButton = "ဖယ်ရှားမည်",
    editorExportTitle = "ဗီဒီယို ပေါင်းစပ်ထုတ်ယူနေသည်",
    editorExportingStatus = "ဗီဒီယို၊ မြန်မာအသံနှင့် စာတန်းများ ပေါင်းနေသည်...",
    editorExportDoneToast = "ဗီဒီယို MP4 ဖိုင်ကို သိမ်းဆည်းပြီးပါပြီ",
    editorSettingsTitle = "တည်းဖြတ်ခန်း ဆက်တင်",
    editorResolutionLabel = "ဗီဒီယို အရည်အသွေး",
    editorBurnCaptionsLabel = "မြန်မာစာတန်း ထည့်သွင်းမည် (CC)",
    editorKeepOrigAudioLabel = "မူရင်းဗီဒီယို နောက်ခံအသံ ထည့်မည်",
    exportRenderingTitle = "ရုပ်ပုံ ပြုလုပ်နေသည်...",
    exportLocationDetailsToggle = "နေရာ အသေးစိတ်",
    exportBackgroundHint = "အက်ပ်ကို ထွက်ထားနိုင်သည်။ ပြီးလျှင် အသိပေးချက် ပို့မည်။",
    exportPauseButton = "ခဏရပ်ရန်",
    exportCancelButton = "မလုပ်တော့ပါ",
    exportReadyTitle = "ဗီဒီယို ထုတ်ပြီးပါပြီ",
    exportReadyBody = "ထုတ်ပြီး တက်ဘ်ထဲတွင် ရှိပါသည်။ Gallery ထဲ မသိမ်းမချင်း ဒီအက်ပ်ထဲမှာသာ ရှိပါမည်။",
    exportStatsFormat = "ထုတ်ချိန် %d စက္ကန့် · တစ်ပြိုင်နက် %d ပိုင်း",
    exportShareButton = "မျှဝေရန်",
    exportDoneButton = "ပြီးပြီ",
    exportedStorageFormat = "ဖုန်းထဲတွင် သိမ်းထားသည် - %s MB",
    recapFairUseButton = "Recap အတွက် Fair Use",
    savedToGalleryToast = "Gallery (Movies/HMA AI) ထဲ သိမ်းပြီးပါပြီ",
    fairUseSheetTitle = "Fair Use ခေါင်းစဉ်နှင့် Hashtag",
    fairUseLoadingStatus = "Gemini AI က Fair Use ခေါင်းစဉ်နှင့် Hashtag များ ဖန်တီးနေသည်...",
    fairUseTitleLabel = "Transformative ခေါင်းစဉ်",
    fairUseHashtagsLabel = "Hashtags",
    fairUseHookLabel = "Description Hook",
    fairUseDisclaimerLabel = "Section 107 Fair Use Disclaimer",
    fairUseCopyAll = "အားလုံး ကူးမည်",
    fairUseCopiedToast = "ကူးယူပြီးပါပြီ",
    fairUseRegenerate = "အသစ်ပြန်ထုတ်မည်",
    exportedScriptsSection = "သိမ်းထားသော .SRT ဇာတ်ညွှန်းများ",
    profileTitle = "HMA AI စတူဒီယို ပရိုဖိုင်",
    profileSubtitle = "Firebase AI Logic (Gemini) ဖြင့် ချိတ်ဆက်အသုံးပြုနေသည်",
    closeLabel = "ပိတ်မည်",
    pasteFromClipboardAction = "ကူးထည့်",
    clipboardDetectedPrefix = "လင့်ခ် တွေ့ရှိ",
    clipboardTapToDownload = "တစ်ချက်နှိပ် ဒေါင်းမည်",
    resolvingLinkStatus = "%s လင့်ခ်ကို ရှာဖွေနေသည်...",
    downloadingVideoStatus = "%s ဗီဒီယို ဒေါင်းလုဒ်ဆွဲနေသည်...",
    savingDownloadedGalleryStatus = "Gallery (Movies/HMA AI) ထဲ သိမ်းနေသည်...",
    downloadedAndStudioToast = "Gallery (Movies/HMA AI) ထဲသိမ်းပြီး Video Studio ဖွင့်လိုက်ပါပြီ",
    cancelDownloadButton = "ရပ်မည်",
    linkErrorInvalid = "TikTok, Facebook, Instagram သို့မဟုတ် တိုက်ရိုက် .mp4 လင့်ခ် မှန်ကန်စွာ ထည့်ပါ။",
    linkErrorPrivate = "ဤ %s ဗီဒီယိုသည် Private (သို့) Login လိုအပ်နေသဖြင့် တိုက်ရိုက်ဒေါင်းမရနိုင်ပါ။ ဖိုင်တွဲမှ ရွေးပေးပါ။",
    linkErrorTooLarge = "ဗီဒီယိုဖိုင် 500 MB ထက် ကြီးနေပါသည်။ ဖုန်းထဲတွင် သိမ်းပြီး ဖိုင်တွဲမှ ရွေးပါ။",
    linkErrorNetwork = "အင်တာနက်ချိတ်ဆက်မှု သို့မဟုတ် လင့်ခ်အခက်အခဲကြောင့် ဒေါင်းလုဒ်မရနိုင်ပါ။",
    editorCaptionStyleLabel = "စာတန်း ဒီဇိုင်း",
    editorCaptionPosLabel = "စာတန်း နေရာ",
    editorCaptionSizeLabel = "စာတန်း အရွယ်",
    editorAutoSyncButton = "အလိုအလျောက် ချိန်ကိုက်",
    editorSyncedStatusFormat = "ချိန်ကိုက်ပြီး (%d ပိုင်း)",
    editorDriftWarningFormat = "%d ပိုင်း အချိန်လွဲနေသည်",
    editorAutoSyncedToastFormat = "ကလစ် %d ပိုင်းနှင့် စာတန်း %d ကြောင်းကို အချိန်ကိုက်ပြီးပါပြီ",
    editorSubtitlesSyncedToastFormat = "စာတန်း %d ကြောင်းကို အသံနှင့် အချိန်ကိုက်ထုတ်ပြီးပါပြီ",
    editorAutoGenSubtitlesButton = "Auto စာတန်း + ချိန်ကိုက်",
    editorSceneTrimLabel = "ဗီဒီယို အပိုင်း ဖြတ်ညှိရန်",
    editorMatchSceneToVoiceButton = "အသံနှင့် ဗီဒီယို ချိန်ကိုက်",
    editorClipDriftOkLabel = "အသံနှင့် ဗီဒီယို ကိုက်ညီသည်",
    editorClipDriftWarnFormat = "အချိန်ကွာဟချက် %+d ms",
    editTabSubtitlesTitle = "စာတန်းနှင့် အချိန်ကိုက်မှု (.SRT)",
    editTabSubtitlesSummaryFormat = "စာတန်း %d ကြောင်း · စုစုပေါင်း %s",
    editTabSubtitlesMissingHint = "အသံအချိန်နှင့် အလိုအလျောက် ချိန်ကိုက်ထားသော စာတန်းများ ထုတ်ယူပါ",
    editorExportSrtAction = ".SRT",
    editorCaptionStudioTitle = "စာတန်း အလှဆင်စတူဒီယို",
    editorCaptionButtonLabel = "စာတန်းစတိုင်",
    editorCaptionPresetsLabel = "အမြန် စတိုင်များ",
    editorCaptionFontLabel = "မြန်မာ ဖောင့်ပုံစံ",
    editorCaptionTextColorLabel = "စာသား အရောင်",
    editorCaptionOutlineLabel = "အနားသတ်မျဉ်း (Outline)",
    editorCaptionOutlineThicknessLabel = "အနားသတ် အထူ",
    editorCaptionOutlineColorLabel = "အနားသတ် အရောင်",
    editorCaptionBoxLabel = "နောက်ခံ ဘောက်စ် (Box)",
    editorCaptionBoxShapeLabel = "ဘောက်စ် ပုံစံ",
    editorCaptionBoxColorLabel = "ဘောက်စ် အရောင်",
    editorCaptionBoxOpacityLabel = "ဘောက်စ် အလင်းပိတ်",
    editorCaptionResetDefault = "မူလအတိုင်း",
    editorCaptionApplyButton = "အသုံးပြုမည်",
    editorCaptionLivePreviewTag = "နမူနာ အစမ်းကြည့်",
    editorCaptionSampleText = "သူတို့ရဲ့ လျှို့ဝှက်ချက်ကို အခုပဲ ဖော်ထုတ်တော့မယ်...",
    editorCaptionOutlineOffLabel = "ပိတ်",
    editorCaptionCustomizeLink = "ဖောင့်၊ အနားသတ်နှင့် ဘောက်စ် ပြင်ဆင်မည်",
    savedProjectVideoMissingNotice = "မူရင်းဗီဒီယိုဖိုင်ကို မတွေ့တော့ပါ — ဇာတ်ညွှန်းကို အသံစတူဒီယိုတွင် ဖွင့်ထားပါသည်",
    exportFloatingReopenLabel = "ပြန်ဖွင့်",
    exportFloatingOpenExportedLabel = "ကြည့်မည်",
    exportFloatingErrorLabel = "ဗီဒီယို ထုတ်ယူမှု မအောင်မြင်ပါ",
    exportSwitchGuardTitle = "MP4 ထုတ်နေဆဲ ဖြစ်ပါသည်",
    exportSwitchGuardBody = "နောက်ကွယ်တွင် MP4 ဗီဒီယို ထုတ်ယူနေဆဲ ဖြစ်ပါသည်။ ဗီဒီယိုအသစ် သို့မဟုတ် အခြား Project သို့ ပြောင်းပါက လက်ရှိ Export ကို ဖျက်သိမ်းပါမည်။",
    exportSwitchGuardConfirm = "Export ဖျက်ပြီး ပြောင်းမည်",
    exportSwitchGuardKeep = "ဆက်လက် Export လုပ်မည်"
)

private fun buildBurmeseStrings() = StudioStrings(
    tabVideo = "ဗီဒီယို",
    tabAudio = "အသံ",
    tabExported = "ထုတ်ပြီး",
    tabEngine = "အင်ဂျင်",
    tabHelp = "အကူအညီ",
    handleBadge = "hma4*4",
    pasteLinkHint = "TikTok, FB, IG သို့မဟုတ် Video လင့်ခ် ထည့်ပါ",
    emptyVideoTitle = "ဗီဒီယို မရှိသေးပါ",
    emptyVideoTip = "TikTok / FB / IG လင့်ခ်ထည့်ပါ (သို့) ဖိုင်တွဲမှ ဗီဒီယိုရွေးပါ",
    pickFromFolder = "ဖိုင်တွဲမှ ရွေးမည်",
    generateRecapCta = "Recap နှင့် Subtitle ထုတ်မည်",
    changeVideo = "ပြောင်းမည်",
    directVideoBadge = "Direct AI",
    keyframeModeBadge = "Smart Frames",
    preparingMediaStatus = "ဗီဒီယိုဖရိန်များကို စစ်ဆေးနေသည်...",
    retryButton = "ထပ်ကြိုးစားမည်",
    banner1Title = "HMA AI ဗီဒီယို RECAP စတူဒီယို",
    banner1Subtitle = "မည်သည့်ဗီဒီယိုကိုမဆို မြန်မာဇာတ်ညွှန်းနှင့် Subtitle အဖြစ် ပြောင်းလဲပါ",
    banner2Title = "အလိုအလျောက် မြန်မာ SUBTITLE (.SRT)",
    banner2Subtitle = "CapCut နှင့် Premiere တွင် တိုက်ရိုက်သုံးနိုင်သော .srt ဖိုင်ထုတ်ပေးသည်",
    banner3Title = "AI VOICEOVER အသံထုတ်စက်",
    banner3Subtitle = "မြန်မာစာ ရိုက်ထည့်ရုံဖြင့် AI Voiceover အသံဖိုင် ထုတ်ယူနိုင်သည်",
    speedLabel = "အမြန်နှုန်း",
    audioEmptyMessage = "ထုတ်လုပ်ထားသော အသံများ ဒီနေရာတွင် ပေါ်လာမည်။",
    burmeseTextPlaceholder = "မြန်မာစာ ရိုက်ပါ...",
    useActiveRecapChip = "Recap စာသား ထည့်မည်",
    viewRecapScriptChip = "Recap ဇာတ်ညွှန်းကြည့်မည်",
    generatingVoiceStatus = "AI အသံဖိုင် ထုတ်လုပ်နေသည်...",
    exportWavButton = ".WAV သိမ်းမည်",
    exportedWavToast = ".WAV အသံဖိုင်ကို သိမ်းဆည်းပြီးပါပြီ",
    openingHookLabel = "အဖွင့် HOOK",
    sceneBeatsLabel = "အခန်းလိုက် ဇာတ်ကြောင်း",
    closingCtaLabel = "အပိတ်စကား",
    copyScriptButton = "စာသားကူးမည်",
    copiedScriptToast = "Recap ဇာတ်ညွှန်းကို ကူးယူပြီးပါပြီ",
    refineTitle = "AI ဖြင့် ပြန်ပြင်မည်",
    refinePlaceholder = "ပိုတိုအောင် သို့မဟုတ် လေသံပြောင်းရန် ရေးပါ...",
    refineQuickPunchy = "ပိုစိတ်လှုပ်ရှားဖွယ်",
    refineQuickBurmese = "မြန်မာစကားပြေပြေ",
    refineQuickShorter = "၄၅ စက္ကန့်စာချုံ့",
    refineApplyButton = "ပြင်မည်",
    exportedTitle = "ထုတ်ပြီး Recap နှင့် Subtitle များ",
    filterAll = "အားလုံး",
    emptyExportedMessage = "တည်းဖြတ်ခန်းမှ ထုတ်သော ဗီဒီယိုများ ဤနေရာတွင် ပေါ်လာမည်။",
    scriptTabLabel = "ဇာတ်ညွှန်း",
    subtitlesTabLabel = "Subtitle (.srt)",
    copySrtButton = ".SRT ကူးမည်",
    exportSrtButton = ".SRT ဖိုင်သိမ်းမည်",
    copiedSrtToast = ".SRT Subtitle ကို ကူးယူပြီးပါပြီ",
    exportedSrtToast = ".SRT ဖိုင်ကို သိမ်းဆည်းပြီးပါပြီ",
    beatsUnit = "ခန်း",
    cuesUnit = "ကြောင်း",
    goToVideoTab = "ဗီဒီယို Tab သို့သွားမည်",
    engineTitle = "AI အင်ဂျင် ဆက်တင်",
    engineSubtitle = "Gemini AI နှင့် HMA AI အင်ဂျင် နှစ်မျိုးမှ နှစ်သက်ရာ ရွေးချယ်ချိန်ညှိပါ",
    outputLanguageTitle = "ထွက်ရှိမည့် ဘာသာစကား",
    toneTitle = "Recap စတိုင်နှင့် လေသံ",
    lengthTitle = "ဇာတ်ညွှန်း အရှည်",
    directorFocusLabel = "အထူးအလေးပေးလိုသည့်အချက်",
    directorFocusPlaceholder = "ဥပမာ - ဇာတ်သိမ်းလှည့်ကွက်ကို အဓိကထားပြောပါ",
    uiLanguageTitle = "App ဘာသာစကား (MM / EN)",
    aiModelInfoTitle = "Gemini AI အင်ဂျင်",
    helpTitle = "HMA AI အသုံးပြုနည်း",
    helpSubtitle = "ဗီဒီယိုမှ မြန်မာ Recap နှင့် Subtitle ထုတ်ယူနည်း ၅ ဆင့်",
    helpHeroTitle = "ပထမဆုံး ဗီဒီယို 5 ဆင့်",
    helpHeroAllWatched = "5 ဆင့်လုံး ကြည့်ပြီး",
    helpHeroProgressPrefix = "ဆင့် ကြည့်ပြီး",
    helpStepVideoTitle = "၁။ ဗီဒီယို ထည့်သွင်းခြင်း",
    helpStepVideoDesc = "ဗီဒီယို Tab ရှိ ဖိုင်တွဲခလုတ်ဖြင့် ဖုန်းထဲမှ ဗီဒီယိုရွေးပါ သို့မဟုတ် တိုက်ရိုက် .mp4 လင့်ခ်ထည့်ပါ။",
    helpStepScriptTitle = "၂။ AI ဇာတ်ညွှန်းနှင့် Subtitle ထုတ်ခြင်း",
    helpStepScriptDesc = "Gemini AI က ဗီဒီယိုအခန်းများကို ဖတ်ရှုပြီး မြန်မာ Recap ဇာတ်ညွှန်းနှင့် .srt Subtitle ဖန်တီးပေးပါမည်။",
    helpStepVoicesTitle = "၃။ AI အသံများ ဖန်တီးခြင်း",
    helpStepVoicesDesc = "အသံ Tab တွင် ဇာတ်ညွှန်းကို ထည့်သွင်းပြီး Voice Persona နှင့် 1.15x အမြန်နှုန်းရွေးကာ AI အသံထုတ်ပါ။",
    helpStepEditTitle = "၄။ အင်ဂျင်နှင့် စတိုင် ချိန်ညှိခြင်း",
    helpStepEditDesc = "အင်ဂျင် Tab တွင် ဘာသာစကား (မြန်မာ/EN)၊ စတိုင် (Dramatic/Shorts) နှင့် အရှည်ကို စိတ်ကြိုက်ပြင်ပါ။",
    helpStepExportTitle = "၅။ .SRT နှင့် .WAV ဖိုင် ထုတ်ယူခြင်း",
    helpStepExportDesc = "ထုတ်ပြီး Tab နှင့် အသံ Tab တို့မှ .srt Subtitle နှင့် .wav အသံဖိုင်များကို CapCut/Premiere သို့ သိမ်းဆည်းပါ။",
    helpMarkDone = "ကြည့်ပြီးမှတ်မည်",
    helpDoneBadge = "ကြည့်ပြီး",
    helpOpenVideoTab = "ဗီဒီယို Tab သွားမည်",
    helpOpenAudioTab = "အသံ Tab သွားမည်",
    helpOpenEngineTab = "အင်ဂျင် Tab သွားမည်",
    helpOpenExportedTab = "ထုတ်ပြီး Tab သွားမည်",
    openStudioButton = "စတူဒီယို ဖွင့်မည်",
    sheetScriptTab = "ဇာတ်ညွှန်း",
    sheetVoicesTab = "အသံများ",
    sheetEditTab = "တည်းဖြတ်",
    sheetPartsSuffix = "ပိုင်း",
    sheetStyleLabel = "စကားပြောပုံစံ",
    sheetReadyPromptNotice = "အခန်းနှင့် စာတန်းအားလုံး prompt ထဲမှာ ပါသည်",
    sheetAudioScenesReadyNotice = "အသံနှင့် ဇာတ်ကွက်များ ခွဲခြမ်းပြီး · prompt ထဲတွင် ပါသည်",
    sheetReadyNoticeDetail = "အားလုံး အဆင်သင့်ဖြစ်အောင် ပြင်ဆင်ထားပါသည်။ Auto စာသား နှိပ်၍ ဇာတ်ညွှန်း ထုတ်လုပ်နိုင်ပါပြီ။",
    sheetAutoScriptButton = "Auto စာသား",
    sheetStopButton = "ရပ်ရန်",
    sheetKeepOpenNote = "ပြီးသည်အထိ app ကို ဖွင့်ထားပါ။",
    sheetManualLabel = "Manual",
    sheetAutoHelperCaption = "Gemini AI က ဇာတ်ညွှန်းနှင့် စာတန်းအားလုံးကို app ထဲမှာပဲ အလိုအလျောက် ဖန်တီးပေးပါမယ်။ ကိုယ်တိုင် ပြင်ရေးချင်ရင် Manual ကို ဖွင့်ပါ။",
    sheetManualPromptLabel = "ကိုယ်ပိုင် Prompt / AI ညွှန်ကြားချက်",
    sheetManualHookLabel = "အဖွင့် Hook စာသား",
    sheetManualBodyLabel = "ဇာတ်ညွှန်း စာသား (တစ်ကြောင်းချင်း Subtitle ဖြစ်မည်)",
    sheetSaveManualButton = "ဇာတ်ညွှန်း သိမ်းမည်",
    sheetSavedManualToast = "Manual ဇာတ်ညွှန်းကို သိမ်းဆည်းပြီးပါပြီ",
    sheetSendToVoicesButton = "အသံများသို့ ပို့မည်",
    voiceBatchGenerateAll = "အားလုံး ထုတ်လုပ်ရန်",
    voiceBatchResumeFormat = "ဆက်ထုတ်မည် (%d ကျန်)",
    chapterProgressBadgeFormat = "အခန်း %d/%d",
    longMovieAutoDetectedFormat = "ဇာတ်လမ်းရှည် (%s) · %d ခန်း (%d ပိုင်း) ခွဲဖတ်စနစ်",
    voiceLinesUnit = "စာကြောင်း",
    voiceRemainingLabel = "ကျန်",
    voicePickerTitle = "အသံ ရွေးပါ",
    voiceLiteTierTitle = "Free · Lite (အခမဲ့ မြန်မာအသံ)",
    voiceLiteTierDesc = "Quota ကန့်သတ်ချက်မရှိ · သီဟ (အမျိုးသား) နှင့် နီလာ (အမျိုးသမီး) · Offline ပါသုံးနိုင်",
    voiceStandardTierTitle = "Standard (Gemini AI TTS)",
    voiceStandardTierDesc = "AI အသံ ၃ မျိုး (Quota ပြည့်ပါက သီဟ/နီလာသို့ အလိုအလျောက် ပြောင်းပေးမည်)",
    voiceEditLinesTitle = "စာကြောင်းများ တည်းဖြတ်ရန်",
    voiceNoLinesYet = "ဇာတ်ညွှန်း Tab တွင် Auto စာသား နှိပ်၍ စာကြောင်းများ ထုတ်ယူပါ",
    voiceAndManual = buildBurmeseVoiceAndManualStrings(),
    editorAndExport = buildBurmeseEditorAndExportStrings(),
    stylingSheet = buildBurmeseStylingSheetStrings(),
    profileAuth = buildBurmeseProfileAuthStrings()
)

private fun buildBurmeseProfileAuthStrings() = StudioProfileAuthStrings(
    profileGuestTitle = "ဧည့်သည် အသုံးပြုမှု · စက်ထဲတွင်သာ",
    profileGuestBody = "Google အကောင့်ဖြင့် ဝင်ရောက်ပါက ဘာသာစကား၊ Theme၊ Voice အမြန်နှုန်းနှင့် Recap ဇာတ်ညွှန်းများကို Cloud တွင် လုံခြုံစွာ Sync သိမ်းပေးပါမည်။",
    profileSignInGoogleButton = "Google အကောင့်ဖြင့် ဝင်ရန်",
    profileSigningInLabel = "Google အကောင့် ချိတ်ဆက်နေသည်...",
    profileSignedInBadge = "Cloud Sync ချိတ်ဆက်ပြီး",
    profileSyncingStatus = "Cloud နှင့် Sync လုပ်နေသည်...",
    profileSyncedStatusFormat = "Sync ပြီး · Recap %d ခု သိမ်းထားသည်",
    profileSyncNowButton = "Sync လုပ်မည်",
    profileSignOutButton = "အကောင့်ထွက်မည်",
    profileSignInCancelledHint = "Google အကောင့် ရွေးချယ်မှု ရပ်ဆိုင်းသွားပါသည်။ ထပ်မံကြိုးစားကြည့်ပါ။",
    privacyCardTitle = "ကိုယ်ရေးအချက်အလက်နှင့် ဒေတာလုံခြုံရေး",
    privacyCardSummary = "Google Sync၊ Gemini AI နှင့် စက်တွင်းဖိုင် ကိုင်တွယ်ပုံ",
    privacyViewDetailsButton = "အသေးစိတ် ကြည့်မည်",
    privacySheetTitle = "ကိုယ်ရေးအချက်အလက်နှင့် ဒေတာလုံခြုံရေး",
    privacySheetSubtitle = "HMA AI ၏ ဒေတာလုံခြုံရေးနှင့် အသုံးပြုမှု အကျဉ်းချုပ်",
    privacyGoogleTitle = "Google အကောင့်နှင့် Cloud Backup",
    privacyGoogleBody = "Google ဖြင့် ဝင်ရောက်မှသာ အမည်၊ အီးမေးလ်၊ ပရိုဖိုင်ပုံနှင့် Recap ဇာတ်ညွှန်း/ဆက်တင်များကို သင့် Firebase အကောင့်ထဲတွင်သာ လုံခြုံစွာ သိမ်းပေးပါမည်။ အကောင့်မဝင်ဘဲ ဧည့်သည်အဖြစ် စက်ထဲတွင်သာလည်း သုံးနိုင်ပါသည်။",
    privacyAiTitle = "Gemini AI ခွဲခြမ်းစိတ်ဖြာမှု",
    privacyAiBody = "သင်ရွေးချယ်သော ဗီဒီယိုဖရိန်များ၊ ဇာတ်ညွှန်း/Chat စာသားနှင့် အသံတောင်းဆိုချက်များကို Firebase AI Logic (App Check လုံခြုံရေးဖြင့်) မှတစ်ဆင့် Gemini သို့ ပေးပို့၍ ဇာတ်ညွှန်း၊ Subtitle နှင့် အသံထုတ်ပေးရန်သာ သုံးပါသည်။",
    privacyLocalTitle = "စက်ထဲတွင်သာ သိမ်းသော မီဒီယာများ",
    privacyLocalBody = "မူရင်း ဗီဒီယိုများ၊ .WAV အသံဖိုင်များနှင့် Export လုပ်ထားသော MP4 ဗီဒီယိုများသည် သင့်ဖုန်းထဲတွင်သာ ရှိနေပါမည်။",
    privacyLinkTitle = "လင့်ခ်ဖြင့် ဗီဒီယို ထည့်သွင်းခြင်း",
    privacyLinkBody = "TikTok, Facebook, Instagram နှင့် Direct MP4 လင့်ခ်များမှ ဗီဒီယိုရယူရာတွင် မိမိပိုင်ဆိုင်သော သို့မဟုတ် တည်းဖြတ်/မျှဝေခွင့်ရှိသော ဗီဒီယိုများကိုသာ အသုံးပြုရန် တာဝန်ရှိပါသည်။",
    deleteCloudButton = "Cloud ဒေတာနှင့် အကောင့် ဖျက်မည်",
    deletingCloudLabel = "Cloud ဒေတာ ဖျက်နေသည်...",
    deleteCloudConfirmTitle = "Cloud ဒေတာအားလုံး ဖျက်သိမ်းမလား?",
    deleteCloudConfirmBody = "သင့် Cloud ပရိုဖိုင်၊ Sync ဆက်တင်များနှင့် Cloud တွင် သိမ်းထားသော Recap ဇာတ်ညွှန်းများအားလုံးကို အပြီးတိုင် ဖျက်သိမ်းပြီး အကောင့်မှ ထွက်ပါမည်။\n\nဖုန်းထဲတွင် သိမ်းထားသော ဗီဒီယိုနှင့် အသံဖိုင်များကိုမူ မဖျက်ဘဲ ချန်ထားပါမည်။",
    deleteCloudConfirmAction = "အပြီးတိုင် ဖျက်မည်",
    deleteCloudCancelAction = "မဖျက်တော့ပါ",
    deleteCloudSuccessToast = "Cloud ဒေတာနှင့် အကောင့်ကို ဖျက်သိမ်းပြီးပါပြီ",
    deleteCloudPartialReauthToast = "Cloud ဒေတာအားလုံး ဖျက်သိမ်းပြီး အကောင့်ထွက်လိုက်ပါပြီ",
    linkOwnershipHint = "မိမိပိုင်ဆိုင်သော သို့မဟုတ် ခွင့်ပြုချက်ရှိသော ဗီဒီယိုလင့်ခ်များကိုသာ ထည့်သွင်းပါ။"
)

private fun buildBurmeseStylingSheetStrings() = StudioStylingSheetStrings(
    toggleShowLabel = "ပြရန်",
    toggleOffLabel = "ပိတ်",
    toggleOnLabel = "ဖွင့်",
    customColorLabel = "စိတ်ကြိုက်အရောင်",
    captionBgNone = "မရှိ",
    captionBgSoft = "ဖျော့",
    captionBgFull = "ပြည့်",
    captionOutlineShort = "အနားကွပ်",
    posTopShort = "အပေါ်",
    posMidShort = "အလယ်",
    posBottomShort = "အောက်",
    sizeSmallShort = "သေး",
    sizeMediumShort = "လတ်",
    sizeLargeShort = "ကြီး",
    titleTextLabel = "ခေါင်းစဉ် စာသား",
    titleTextPlaceholder = "ဗီဒီယို ခေါင်းစဉ် ရိုက်ထည့်ပါ...",
    titleBgLabel = "ခေါင်းစဉ် နောက်ခံ",
    titleDragHint = "ခေါင်းစဉ်ကို ပုံပေါ်တွင် ဖိဆွဲ၍ နေရာရွှေ့နိုင်သည်။",
    logoLabel = "လိုဂို",
    logoReplaceAction = "အစားထိုးရန်",
    logoSizeLabel = "အရွယ်",
    logoOpacityLabel = "မြင်သာမှု",
    logoPositionLabel = "နေရာ",
    logoDragHint = "လိုဂိုကို ပုံပေါ်တွင် ဖိဆွဲ၍ နေရာရွှေ့နိုင်သည်။",
    logoWatermarkLabel = "Watermark",
    logoWatermarkHint = "ဗီဒီယိုပေါ်တွင် \"Made With HMA AI\" ကို ထည့်ပေးပြီး ၁၀ စက္ကန့်တိုင်း နေရာပြောင်းသည်။",
    videoRatioLabel = "ရေးရှိုး",
    videoScaleLabel = "အရွယ်အစား",
    videoMirrorLabel = "မှန်ပြောင်း",
    videoMirrorHint = "ဗီဒီယိုတိုင်းတွင် သုံးမည်။ အစမ်းကြည့်တွင်ရော ထုတ်သည့် ဗီဒီယိုတွင်ပါ။ ရေးရှိုး ပြောင်းလျှင် ဗီဒီယို တစ်ခုလုံး အလယ်တွင် ပေါ်ပြီး ကျန်နေရာတွင် ၎င်းကိုပင် မှုန်ဝါးအောင် ပြမည်။ မှုန်ဝါး အကွက်များ ဗီဒီယိုနှင့်အတူ ရွေ့မည်။ လိုဂို၊ ခေါင်းစဉ်နှင့် စာတန်းများ မပြောင်းပါ။",
    videoBlurBoxLabel = "စာတန်းဖုံးအကွက် (Blur)",
    videoBlurBoxHint = "မူရင်းစာတန်းများကို ဖုံးအုပ်ရန် ဗီဒီယိုပေါ်တွင် မှုန်ဝါးအကွက်ကို ဖိဆွဲ၍ ချိန်ညှိနိုင်သည်။",
    videoRemoveUnusedLabel = "မလိုအပ်တာ ဖယ်ရှားရန်",
    videoRemoveUnusedSummaryFormat = "အသံမရှိသည့် %d နေရာ ဖြတ်ပြီး · %s → %s",
    videoRemoveUnusedNoGaps = "အသံနှင့် ဗီဒီယို အပြည့်အဝ ကိုက်ညီပြီးသား ဖြစ်နေပါသည်",
    videoRemoveUnusedHint = "ဤဗီဒီယိုအတွက်သာ။ အသံပြောနေချိန်က ပုံကိုသာ ထားပြီး ကျန်တာကို ဖြတ်ထုတ်မည်။ ဘာမှ မဖျက်ပါ။ ပိတ်လိုက်လျှင် အားလုံး ပြန်ရမည်။",
    frameThicknessLabel = "အရွယ်",
    frameHint = "ဗီဒီယိုတိုင်းတွင် ဤဘောင်ကို သုံးမည်။ အစမ်းကြည့်တွင်ရော ထုတ်သည့် ဗီဒီယိုတွင်ပါ။ အရွယ်အစား လျှော့ထားလျှင်လည်း ဘောင်သည် ဗီဒီယို၏ အနားအတိုင်း လိုက်မည်။",
    colorIntensityLabel = "ပြင်းအား",
    colorFilterHint = "ဗီဒီယိုတိုင်းတွင် ဤအရောင်ကို သုံးမည်။ အစမ်းကြည့်တွင်ရော ထုတ်သည့် ဗီဒီယိုတွင်ပါ။ လိုဂို၊ ခေါင်းစဉ်နှင့် စာတန်းများ မူရင်း အရောင် အတိုင်း ရှိမည်။"
)

private fun buildEnglishVoiceAndManualStrings() = StudioVoiceAndManualStrings(
    importSubtitleTitle = "Import SRT / VUB Subtitles",
    importSubtitleHint = "Sync external dialogue directly with chapters in long movie recaps",
    importSubtitleAction = "Browse",
    subtitleAttachedFormat = "%s · %d cues (to %s)",
    subtitleOffsetLabel = "Timing Offset",
    subtitleResetOffset = "Reset 0s",
    subtitleChapterSyncReady = "Dialogue lines will auto-sync per chapter in Gemini AI recap",
    subtitlePreviewLabel = "Synced Preview",
    subtitleImportedToastFormat = "Loaded %s (%d cues)",
    subtitleRemoveAction = "Remove",
    subtitleReplaceAction = "Replace",
    voicePreviewAction = "Preview",
    voiceStopPreviewAction = "Stop",
    voicePreviewPlayingLabel = "Playing preview...",
    voicePreviewSourceCustom = "Previewing your typed text",
    voicePreviewSourceScript = "Previewing current script line",
    voicePreviewSourceSample = "Previewing Burmese studio sample",
    voiceUseSampleChip = "Sample",
    voiceUseLiveTextChip = "Text / Script",
    voiceBurmeseClarityBadge = "Loud Broadcast HD",
    manualOpenAiButton = "Open ChatGPT",
    manualOpenAiCaption = "Open ChatGPT or Gemini here, paste the copied prompt, and paste the answer back.",
    manualCopyPromptButton = "Copy Prompt",
    manualPasteAnswerButton = "Paste Answer",
    manualAnswerInputHint = "Or paste the answer here",
    manualApplyAnswerButton = "Apply Answer",
    manualPromptCopiedToast = "Full prompt copied to clipboard",
    manualAnswerAppliedToastFormat = "Imported %d parts from answer",
    manualAnswerEmptyToast = "No answer text found. Copy the AI response and paste again.",
    previousAnswerPartsFormat = "%d parts from previous answer",
    analyzingSpeakersNotice = "Analyzing speakers & characters...",
    promptSubtitlesReadyFormat = "All %d subtitle lines included in prompt · 0:00-%s",
    promptScenesReadyFormat = "All %d scene parts included in prompt · 0:00-%s",
    promptSpeakersDetectedFormat = "%d voices detected · speaker turns included in prompt · Characters: %s",
    promptSpeakersCountOnlyFormat = "%d voices detected · speaker turns included in prompt",
    engineSelectorTitle = "Select Active AI Engine",
    engineActiveBadge = "Active",
    engineHmaTitle = "HMA AI Engine",
    engineHmaTag = "Burmese Recap Director",
    engineHmaDesc = "Specialized Burmese movie recap pipeline tuned for scroll-stopping hooks, character speaker rosters, Fair Use framing & crisp broadcast voiceovers.",
    engineGeminiTitle = "Gemini AI Engine",
    engineGeminiTag = "Multimodal Balanced",
    engineGeminiDesc = "Balanced multimodal video analysis for clean narration scripts, accurate subtitles, Fair Use metadata & smooth studio speech.",
    engineWorkflowChips = "Script · Speakers · Fair Use · Voice",
    engineSwitchedToastFormat = "Switched to %s",
    engineSwitcherTooltip = "Switch AI Engine",
    voiceFreeBadge = "FREE",
    voiceQuotaFallbackNoticeFormat = "Gemini quota reached — switched automatically to Free %s",
    voiceOfflineFallbackNoticeFormat = "No internet — generated using offline device %s TTS",
    engineDefaultVoiceTitle = "Default Narration Voice (Ready From Start)",
    engineDefaultVoiceDesc = "Start directly with unlimited Free Thiha (Middle-Aged Narrator) or Nilar (Female) in loud broadcast HD — no quota wait",
    voiceQuickMaleChip = "Thiha (Narrator)",
    voiceQuickFemaleChip = "Nilar (Female)",
    voiceMoreVoicesChip = "All Voices",
    voiceSpeedSliderTitle = "Voice Playback Speed (0.5x – 2.0x)",
    voiceSpeedResetLabel = "Default",
    linkErrorUnsupported = "YouTube and this webpage cannot be downloaded directly. Use TikTok, FB, IG, .mp4, or pick from Folder.",
    unsupportedLinkBannerHint = "YouTube links aren't supported — use TikTok, FB, IG, .mp4, or pick from Folder.",
    sheetDirectEditorToggle = "Write / Edit Hook & Script Directly",
    voiceResetAllAction = "Reset All",
    voiceRegenerateLineAction = "Regenerate line",
    voicePlayAllSequence = "Play All",
    voiceStopSequence = "Stop",
    voiceSaveCombinedWav = "Save Combined .WAV",
    voiceCombinedWavToast = "Combined .WAV narration saved",
    voicePreparingWavStatus = "Preparing .WAV audio...",
    voiceDurationSummaryFormat = "Voice %s / Video %s",
    voiceExceedsVideoHint = "Narration is longer than video — try increasing speed",
    voiceLinesPreservedToastFormat = "Script updated · kept audio for %d unchanged lines",
    refineSuccessToastFormat = "Script refined · kept audio for %d unchanged lines",
    refineSuccessSimpleToast = "Script refined with AI",
    savedVoicesRestoredFormat = "Restored %d saved voice clips automatically"
)

private fun buildEnglishEditorAndExportStrings() = StudioEditorAndExportStrings(
    openEditorRoomButton = "Open Editor Room",
    allVoicesReadyFormat = "All %d voices ready",
    editorTipInstruction = "Tap any clip on the timeline to split, adjust voice/video speed, or remove.",
    editorAudioSpeedTag = "Voice",
    editorVideoSpeedTag = "Video",
    editorClipInspectorTitle = "Edit Clip",
    editorClipTextLabel = "Subtitle / Line Text",
    editorVoiceSpeedLabel = "Voiceover Speed",
    editorVideoSpeedLabel = "Video Speed",
    editorMuteClipLabel = "Mute this voice clip",
    editorSplitClipButton = "Split Clip",
    editorRemoveClipButton = "Remove Clip",
    editorExportTitle = "Exporting Merged MP4",
    editorExportingStatus = "Merging paced video, Burmese voiceover & captions...",
    editorExportDoneToast = "Merged MP4 video saved successfully",
    editorSettingsTitle = "Editor Export Settings",
    editorResolutionLabel = "Output Resolution",
    editorBurnCaptionsLabel = "Burn Burmese Captions (CC)",
    editorKeepOrigAudioLabel = "Keep Original Video Audio",
    exportRenderingTitle = "Rendering video...",
    exportLocationDetailsToggle = "Location details",
    exportBackgroundHint = "You can leave the app. You'll be notified when ready.",
    exportPauseButton = "Pause",
    exportCancelButton = "Cancel",
    exportReadyTitle = "Video ready",
    exportReadyBody = "Saved in the Exported tab. It stays inside this app until you save it to your Gallery.",
    exportStatsFormat = "Rendered in %ds · %d clips merged",
    exportShareButton = "Share",
    exportDoneButton = "Done",
    exportedStorageFormat = "Stored on device - %s MB",
    recapFairUseButton = "Fair Use for Recap",
    savedToGalleryToast = "Saved to Gallery (Movies/HMA AI)",
    fairUseSheetTitle = "Fair Use Title & Disclaimer",
    fairUseLoadingStatus = "Gemini AI is crafting Fair Use title, hashtags & disclaimer...",
    fairUseTitleLabel = "Transformative Title",
    fairUseHashtagsLabel = "Hashtags",
    fairUseHookLabel = "Description Hook",
    fairUseDisclaimerLabel = "Section 107 Fair Use Disclaimer",
    fairUseCopyAll = "Copy All",
    fairUseCopiedToast = "Copied to clipboard",
    fairUseRegenerate = "Regenerate",
    exportedScriptsSection = "Saved .SRT Scripts",
    profileTitle = "HMA AI Studio Profile",
    profileSubtitle = "Connected via Firebase AI Logic (Gemini)",
    closeLabel = "Close",
    pasteFromClipboardAction = "Paste",
    clipboardDetectedPrefix = "link detected",
    clipboardTapToDownload = "Tap to download",
    resolvingLinkStatus = "Resolving %s link...",
    downloadingVideoStatus = "Downloading %s video...",
    savingDownloadedGalleryStatus = "Saving to Gallery (Movies/HMA AI)...",
    downloadedAndStudioToast = "Saved to Movies/HMA AI & opened in Video Studio",
    cancelDownloadButton = "Cancel",
    linkErrorInvalid = "Please paste a valid TikTok, Facebook, Instagram, or direct .mp4 link.",
    linkErrorPrivate = "This %s video is private or login-gated. Save it locally and pick from Folder.",
    linkErrorTooLarge = "Video exceeds the 500 MB download limit. Pick a saved file from Folder instead.",
    linkErrorNetwork = "Could not download this video link due to a network or server error.",
    editorCaptionStyleLabel = "Caption Style",
    editorCaptionPosLabel = "Caption Position",
    editorCaptionSizeLabel = "Caption Size",
    editorAutoSyncButton = "Auto-Sync",
    editorSyncedStatusFormat = "Synced (%d clips)",
    editorDriftWarningFormat = "%d out of sync",
    editorAutoSyncedToastFormat = "Auto-synced %d clips & %d subtitle cues",
    editorSubtitlesSyncedToastFormat = "Generated %d voice-synced subtitle cues",
    editorAutoGenSubtitlesButton = "Auto Subtitles & Sync",
    editorSceneTrimLabel = "Source Video Scene Trim",
    editorMatchSceneToVoiceButton = "Match Scene to Voice",
    editorClipDriftOkLabel = "Video & voice synced",
    editorClipDriftWarnFormat = "Sync offset %+d ms",
    editTabSubtitlesTitle = "Subtitles & Timeline Sync (.SRT)",
    editTabSubtitlesSummaryFormat = "%d cues · Total %s",
    editTabSubtitlesMissingHint = "Auto-generate phrase-split subtitles synced to voice timing",
    editorExportSrtAction = ".SRT",
    editorCaptionStudioTitle = "Caption Style Studio",
    editorCaptionButtonLabel = "Style",
    editorCaptionPresetsLabel = "Quick Presets",
    editorCaptionFontLabel = "Burmese Font Style",
    editorCaptionTextColorLabel = "Text Color",
    editorCaptionOutlineLabel = "Outline & Stroke",
    editorCaptionOutlineThicknessLabel = "Outline Thickness",
    editorCaptionOutlineColorLabel = "Outline Color",
    editorCaptionBoxLabel = "Background Box",
    editorCaptionBoxShapeLabel = "Box Shape",
    editorCaptionBoxColorLabel = "Box Color",
    editorCaptionBoxOpacityLabel = "Box Opacity",
    editorCaptionResetDefault = "Reset",
    editorCaptionApplyButton = "Apply Style",
    editorCaptionLivePreviewTag = "LIVE PREVIEW",
    editorCaptionSampleText = "Their secret is about to be uncovered...",
    editorCaptionOutlineOffLabel = "Off",
    editorCaptionCustomizeLink = "Customize font, outline & box",
    savedProjectVideoMissingNotice = "Source video is unavailable — opened script in Audio Studio",
    exportFloatingReopenLabel = "Open",
    exportFloatingOpenExportedLabel = "View",
    exportFloatingErrorLabel = "Video export failed",
    exportSwitchGuardTitle = "MP4 Export Running",
    exportSwitchGuardBody = "An MP4 export is currently running in the background. Switching to another video or saved project will cancel the active export.",
    exportSwitchGuardConfirm = "Cancel Export & Switch",
    exportSwitchGuardKeep = "Keep Exporting"
)

private fun buildEnglishStrings() = StudioStrings(
    tabVideo = "Video",
    tabAudio = "Audio",
    tabExported = "Exported",
    tabEngine = "Engine",
    tabHelp = "Help",
    handleBadge = "hma4*4",
    pasteLinkHint = "Paste TikTok, FB, IG, or video link",
    emptyVideoTitle = "No videos yet",
    emptyVideoTip = "Paste a TikTok, Facebook, Instagram, or MP4 link — or pick from folder",
    pickFromFolder = "Pick from Folder",
    generateRecapCta = "Generate Recap & Subtitles",
    changeVideo = "Change",
    directVideoBadge = "Direct AI",
    keyframeModeBadge = "Smart Frames",
    preparingMediaStatus = "Inspecting video frames...",
    retryButton = "Retry",
    banner1Title = "HMA AI VIDEO RECAP STUDIO",
    banner1Subtitle = "Turn any movie clip into Burmese narration & timecoded subtitles",
    banner2Title = "AUTO BURMESE SUBTITLES (.SRT)",
    banner2Subtitle = "Export clean .srt subtitle files ready for CapCut & Premiere",
    banner3Title = "AI VOICEOVER GENERATOR",
    banner3Subtitle = "Type Burmese text and generate downloadable studio voiceover audio",
    speedLabel = "Speed",
    audioEmptyMessage = "Generated audio tracks will appear here.",
    burmeseTextPlaceholder = "Type Burmese text...",
    useActiveRecapChip = "Load Recap Script",
    viewRecapScriptChip = "View Recap Script",
    generatingVoiceStatus = "Generating AI voiceover...",
    exportWavButton = "Save .WAV",
    exportedWavToast = ".WAV audio saved successfully",
    openingHookLabel = "OPENING HOOK",
    sceneBeatsLabel = "SCENE-BY-SCENE NARRATION",
    closingCtaLabel = "CLOSING CTA",
    copyScriptButton = "Copy Script",
    copiedScriptToast = "Full recap script copied to clipboard",
    refineTitle = "Refine with AI",
    refinePlaceholder = "Ask AI to rewrite, shorten, or adjust tone...",
    refineQuickPunchy = "More dramatic",
    refineQuickBurmese = "Natural Burmese",
    refineQuickShorter = "Shorten to 45s",
    refineApplyButton = "Rewrite",
    exportedTitle = "Exported Recaps & Subtitles",
    filterAll = "All",
    emptyExportedMessage = "Videos exported from the editor will appear here.",
    scriptTabLabel = "Script",
    subtitlesTabLabel = "Subtitles (.srt)",
    copySrtButton = "Copy .SRT",
    exportSrtButton = "Save .SRT File",
    copiedSrtToast = ".SRT subtitles copied to clipboard",
    exportedSrtToast = ".SRT file saved successfully",
    beatsUnit = "beats",
    cuesUnit = "cues",
    goToVideoTab = "Go to Video Tab",
    engineTitle = "AI Engine Settings",
    engineSubtitle = "Choose between Gemini AI and HMA AI engines across every Studio workflow",
    outputLanguageTitle = "Output Language",
    toneTitle = "Recap Style & Tone",
    lengthTitle = "Script Length",
    directorFocusLabel = "Director Focus (Optional)",
    directorFocusPlaceholder = "e.g. Highlight the plot twist or main character's motive",
    uiLanguageTitle = "App Interface Language",
    aiModelInfoTitle = "Gemini AI Engine",
    helpTitle = "How to Use HMA AI",
    helpSubtitle = "5 steps from video clip to Burmese recap, voiceover & subtitles",
    helpHeroTitle = "First Video in 5 Steps",
    helpHeroAllWatched = "All 5 steps completed",
    helpHeroProgressPrefix = "of 5 steps done",
    helpStepVideoTitle = "1. Load Your Video",
    helpStepVideoDesc = "Tap the folder button on the Video tab to select a local clip, or paste a direct .mp4 video link.",
    helpStepScriptTitle = "2. Generate Script & Subtitles",
    helpStepScriptDesc = "Gemini analyzes the scenes and creates a Burmese voiceover recap script with timecoded .srt cues.",
    helpStepVoicesTitle = "3. Create AI Voiceover",
    helpStepVoicesDesc = "Load the script or type Burmese text on the Audio tab, pick a voice persona & speed, and generate audio.",
    helpStepEditTitle = "4. Tune AI Engine & Style",
    helpStepEditDesc = "Customize output language, narration tone, length, and director focus inside the Engine tab.",
    helpStepExportTitle = "5. Export .SRT & .WAV Files",
    helpStepExportDesc = "Save .srt subtitles from Exported or .wav narration clips from Audio for CapCut & Premiere.",
    helpMarkDone = "Mark Done",
    helpDoneBadge = "Done",
    helpOpenVideoTab = "Open Video Tab",
    helpOpenAudioTab = "Open Audio Tab",
    helpOpenEngineTab = "Open Engine Tab",
    helpOpenExportedTab = "Open Exported Tab",
    openStudioButton = "Open Video Studio",
    sheetScriptTab = "Script",
    sheetVoicesTab = "Voices",
    sheetEditTab = "Edit",
    sheetPartsSuffix = "parts",
    sheetStyleLabel = "Narration Style",
    sheetReadyPromptNotice = "Video timeline & scenes ready in prompt",
    sheetAudioScenesReadyNotice = "Audio & scenes indexed · included in prompt",
    sheetReadyNoticeDetail = "Everything is ready. Tap Auto Script to generate narration and Burmese .srt subtitles.",
    sheetAutoScriptButton = "Auto Script",
    sheetStopButton = "Stop",
    sheetKeepOpenNote = "Keep the app open until finished.",
    sheetManualLabel = "Manual",
    sheetAutoHelperCaption = "Gemini AI generates the full script and subtitles directly inside the app. Turn on Manual to write custom prompts or edit lines.",
    sheetManualPromptLabel = "Custom Prompt / AI Direction",
    sheetManualHookLabel = "Opening Hook Line",
    sheetManualBodyLabel = "Script Lines (each line becomes a timed subtitle)",
    sheetSaveManualButton = "Save Script",
    sheetSavedManualToast = "Manual script saved",
    sheetSendToVoicesButton = "Send to Voices",
    voiceBatchGenerateAll = "Generate All",
    voiceBatchResumeFormat = "Resume (%d left)",
    chapterProgressBadgeFormat = "Chapter %d/%d",
    longMovieAutoDetectedFormat = "Long movie (%s) · %d chapters (%d parts)",
    voiceLinesUnit = "lines",
    voiceRemainingLabel = "left",
    voicePickerTitle = "Choose Voice",
    voiceLiteTierTitle = "Free · Lite (Unlimited Burmese)",
    voiceLiteTierDesc = "Zero quota cap · Free Thiha (Male) & Nilar (Female) · Offline fallback ready",
    voiceStandardTierTitle = "Standard (Gemini AI TTS)",
    voiceStandardTierDesc = "3 Gemini studio voices (auto-switches to Free Thiha/Nilar if quota hits)",
    voiceEditLinesTitle = "Edit Script Lines",
    voiceNoLinesYet = "Run Auto Script on the Script tab to populate voice lines",
    voiceAndManual = buildEnglishVoiceAndManualStrings(),
    editorAndExport = buildEnglishEditorAndExportStrings(),
    stylingSheet = buildEnglishStylingSheetStrings(),
    profileAuth = buildEnglishProfileAuthStrings()
)

private fun buildEnglishProfileAuthStrings() = StudioProfileAuthStrings(
    profileGuestTitle = "Guest Mode · Local Only",
    profileGuestBody = "Sign in with Google to back up and sync your studio language, theme, voice speeds, and recap scripts across devices.",
    profileSignInGoogleButton = "Sign in with Google",
    profileSigningInLabel = "Signing in with Google...",
    profileSignedInBadge = "Cloud Connected",
    profileSyncingStatus = "Syncing with cloud...",
    profileSyncedStatusFormat = "Synced · %d recaps backed up",
    profileSyncNowButton = "Sync Now",
    profileSignOutButton = "Sign Out",
    profileSignInCancelledHint = "Google Sign-In was cancelled. Please select an account to try again.",
    privacyCardTitle = "Privacy & Data Safety",
    privacyCardSummary = "How Google Sync, Gemini AI & device files work",
    privacyViewDetailsButton = "View Details",
    privacySheetTitle = "Privacy & Data Safety",
    privacySheetSubtitle = "Transparent overview of how HMA AI handles your data",
    privacyGoogleTitle = "Google Sign-In & Cloud Backup",
    privacyGoogleBody = "Optional Google Sign-In stores only your display name, email, avatar URL, preferences, and recap scripts privately under your own Firebase account. You can also use HMA AI in local-only Guest Mode.",
    privacyAiTitle = "Gemini AI Processing",
    privacyAiBody = "Selected video frames, prompts, chat messages, and narration requests are transmitted securely via Firebase AI Logic with App Check solely to generate your scripts, subtitles, and voiceovers.",
    privacyLocalTitle = "On-Device Media & Exports",
    privacyLocalBody = "Source video files, generated .WAV audio clips, and exported MP4 videos remain stored locally on your device unless you explicitly share them.",
    privacyLinkTitle = "Social & Direct Link Imports",
    privacyLinkBody = "When importing from TikTok, Facebook, Instagram, or direct MP4 links, you are responsible for using only videos you own or have permission to edit and publish.",
    deleteCloudButton = "Delete Cloud Data & Account",
    deletingCloudLabel = "Deleting cloud data...",
    deleteCloudConfirmTitle = "Delete Cloud Data & Account?",
    deleteCloudConfirmBody = "This permanently deletes your cloud profile preferences and all backed-up recap scripts from Firebase, and closes your account session.\n\nLocally saved videos, voiceovers, and exported MP4 files on your device will stay intact.",
    deleteCloudConfirmAction = "Delete Permanently",
    deleteCloudCancelAction = "Cancel",
    deleteCloudSuccessToast = "Cloud data and account deleted",
    deleteCloudPartialReauthToast = "All cloud data wiped and signed out cleanly",
    linkOwnershipHint = "Import only videos you own or have permission to edit and publish."
)

private fun buildEnglishStylingSheetStrings() = StudioStylingSheetStrings(
    toggleShowLabel = "Show",
    toggleOffLabel = "Off",
    toggleOnLabel = "On",
    customColorLabel = "Custom color",
    captionBgNone = "None",
    captionBgSoft = "Soft",
    captionBgFull = "Solid",
    captionOutlineShort = "Outline",
    posTopShort = "Top",
    posMidShort = "Middle",
    posBottomShort = "Bottom",
    sizeSmallShort = "Small",
    sizeMediumShort = "Medium",
    sizeLargeShort = "Large",
    titleTextLabel = "Title text",
    titleTextPlaceholder = "Enter persistent video title...",
    titleBgLabel = "Title backdrop",
    titleDragHint = "Drag the title directly on the video preview to reposition.",
    logoLabel = "Logo",
    logoReplaceAction = "Replace",
    logoSizeLabel = "Size",
    logoOpacityLabel = "Opacity",
    logoPositionLabel = "Position",
    logoDragHint = "Drag the logo directly on the video preview to reposition.",
    logoWatermarkLabel = "Watermark",
    logoWatermarkHint = "Adds \"Made With HMA AI\" on the video and shifts corners every 10 seconds.",
    videoRatioLabel = "Ratio",
    videoScaleLabel = "Scale",
    videoMirrorLabel = "Mirror",
    videoMirrorHint = "Applies to video footage in both preview and export. Changing ratio centers the whole video with blurred side fill. Blur boxes move with the video. Logo, Title & Captions stay unchanged.",
    videoBlurBoxLabel = "Subtitle Blur Box",
    videoBlurBoxHint = "Drag or resize the frosted cover box directly on the preview to mask burnt-in subtitles.",
    videoRemoveUnusedLabel = "Remove Unused",
    videoRemoveUnusedSummaryFormat = "Trimmed %d silent gaps · %s → %s",
    videoRemoveUnusedNoGaps = "Timeline is already tightly matched to voiceover",
    videoRemoveUnusedHint = "Non-destructive for this video. Keeps footage during narration and trims silent gaps; nothing is deleted if toggled off.",
    frameThicknessLabel = "Width",
    frameHint = "Applies this border frame in both preview and exported video, following the inner video edge even when zoomed.",
    colorIntensityLabel = "Intensity",
    colorFilterHint = "Applies color grading to video footage in preview and export. Logo, Title & Captions keep their original colors."
)
