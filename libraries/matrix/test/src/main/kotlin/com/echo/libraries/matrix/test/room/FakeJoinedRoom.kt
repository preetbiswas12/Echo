/*
 * Copyright (c) 2025 Element Creations Ltd.
 * Copyright 2025 New Vector Ltd.
 *
 * SPDX-License-Identifier: AGPL-3.0-only OR LicenseRef-Element-Commercial.
 * Please see LICENSE files in the repository root for full details.
 */

package com.echo.libraries.matrix.test.room

import com.echo.libraries.core.bool.orFalse
import com.echo.libraries.matrix.api.core.DeviceId
import com.echo.libraries.matrix.api.core.EventId
import com.echo.libraries.matrix.api.core.ProgressCallback
import com.echo.libraries.matrix.api.core.RoomAlias
import com.echo.libraries.matrix.api.core.SendHandle
import com.echo.libraries.matrix.api.core.ThreadId
import com.echo.libraries.matrix.api.core.UserId
import com.echo.libraries.matrix.api.encryption.identity.IdentityStateChange
import com.echo.libraries.matrix.api.room.BaseRoom
import com.echo.libraries.matrix.api.room.CreateTimelineParams
import com.echo.libraries.matrix.api.room.IntentionalMention
import com.echo.libraries.matrix.api.room.JoinedRoom
import com.echo.libraries.matrix.api.room.RoomInfo
import com.echo.libraries.matrix.api.room.RoomMembersState
import com.echo.libraries.matrix.api.room.RoomNotificationSettingsState
import com.echo.libraries.matrix.api.room.SendQueueUpdate
import com.echo.libraries.matrix.api.room.history.RoomHistoryVisibility
import com.echo.libraries.matrix.api.room.join.JoinRule
import com.echo.libraries.matrix.api.room.knock.KnockRequest
import com.echo.libraries.matrix.api.room.location.LiveLocationShare
import com.echo.libraries.matrix.api.room.powerlevels.RoomPowerLevelsValues
import com.echo.libraries.matrix.api.room.powerlevels.UserRoleChange
import com.echo.libraries.matrix.api.roomdirectory.RoomVisibility
import com.echo.libraries.matrix.api.timeline.Timeline
import com.echo.libraries.matrix.api.widget.MatrixWidgetDriver
import com.echo.libraries.matrix.api.widget.MatrixWidgetSettings
import com.echo.libraries.matrix.test.AN_EVENT_ID
import com.echo.libraries.matrix.test.notificationsettings.FakeNotificationSettingsService
import com.echo.libraries.matrix.test.room.threads.FakeThreadsListService
import com.echo.libraries.matrix.test.timeline.FakeTimeline
import com.echo.tests.testutils.lambda.lambdaError
import com.echo.tests.testutils.simulateLongTask
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope

class FakeJoinedRoom(
    val baseRoom: FakeBaseRoom = FakeBaseRoom(),
    override val liveTimeline: Timeline = FakeTimeline(),
    override val roomCoroutineScope: CoroutineScope = TestScope(),
    override val syncUpdateFlow: StateFlow<Long> = MutableStateFlow(0),
    override val roomTypingMembersFlow: Flow<List<UserId>> = MutableStateFlow(emptyList()),
    override val identityStateChangesFlow: Flow<List<IdentityStateChange>> = MutableStateFlow(emptyList()),
    override val roomNotificationSettingsStateFlow: StateFlow<RoomNotificationSettingsState> =
        MutableStateFlow(RoomNotificationSettingsState.Unknown),
    override val knockRequestsFlow: Flow<List<KnockRequest>> = MutableStateFlow(emptyList()),
    override val threadsListService: FakeThreadsListService = FakeThreadsListService(),
    private val roomNotificationSettingsService: FakeNotificationSettingsService = FakeNotificationSettingsService(),
    private var createTimelineResult: (CreateTimelineParams) -> Result<Timeline> = { lambdaError() },
    private val editMessageLambda: (EventId, String, String?, List<IntentionalMention>) -> Result<Unit> = { _, _, _, _ -> lambdaError() },
    private val progressCallbackValues: List<Pair<Long, Long>> = emptyList(),
    private val generateWidgetWebViewUrlResult: (MatrixWidgetSettings, String, String?, String?) -> Result<String> = { _, _, _, _ -> lambdaError() },
    private val getWidgetDriverResult: (MatrixWidgetSettings) -> Result<MatrixWidgetDriver> = { lambdaError() },
    private val typingNoticeResult: (Boolean) -> Result<Unit> = { lambdaError() },
    private val inviteUserResult: (UserId) -> Result<Unit> = { lambdaError() },
    private val setNameResult: (String) -> Result<Unit> = { lambdaError() },
    private val setTopicResult: (String) -> Result<Unit> = { lambdaError() },
    private val updateAvatarResult: (String, ByteArray) -> Result<Unit> = { _, _ -> lambdaError() },
    private val removeAvatarResult: () -> Result<Unit> = { lambdaError() },
    private val updateUserRoleResult: (List<UserRoleChange>) -> Result<Unit> = { lambdaError() },
    private val updatePowerLevelsResult: (RoomPowerLevelsValues) -> Result<Unit> = { lambdaError() },
    private val resetPowerLevelsResult: () -> Result<Unit> = { lambdaError() },
    private val reportContentResult: (EventId, String, UserId?) -> Result<Unit> = { _, _, _ -> lambdaError() },
    private val kickUserResult: (UserId, String?) -> Result<Unit> = { _, _ -> lambdaError() },
    private val banUserResult: (UserId, String?) -> Result<Unit> = { _, _ -> lambdaError() },
    private val unBanUserResult: (UserId, String?) -> Result<Unit> = { _, _ -> lambdaError() },
    private val ignoreDeviceTrustAndResendResult: (Map<UserId, List<DeviceId>>, SendHandle) -> Result<Unit> = { _, _ -> lambdaError() },
    private val withdrawVerificationAndResendResult: (List<UserId>, SendHandle) -> Result<Unit> = { _, _ -> lambdaError() },
    private val updateCanonicalAliasResult: (RoomAlias?, List<RoomAlias>) -> Result<Unit> = { _, _ -> lambdaError() },
    private val updateRoomVisibilityResult: (RoomVisibility) -> Result<Unit> = { lambdaError() },
    private val updateRoomHistoryVisibilityResult: (RoomHistoryVisibility) -> Result<Unit> = { lambdaError() },
    private val publishRoomAliasInRoomDirectoryResult: (RoomAlias) -> Result<Boolean> = { lambdaError() },
    private val removeRoomAliasFromRoomDirectoryResult: (RoomAlias) -> Result<Boolean> = { lambdaError() },
    private val enableEncryptionResult: () -> Result<Unit> = { lambdaError() },
    private val updateJoinRuleResult: (JoinRule) -> Result<Unit> = { lambdaError() },
    private val setSendQueueEnabledResult: (Boolean) -> Unit = { _: Boolean -> },
    private val liveLocationSharesFlow: Flow<List<LiveLocationShare>> = MutableStateFlow(emptyList()),
    private val startLiveLocationShareResult: (Long) -> Result<EventId> = { lambdaError() },
    private val stopLiveLocationShareResult: () -> Result<Unit> = { lambdaError() },
    private val sendLiveLocationResult: (String) -> Result<Unit> = { lambdaError() },
    private val setOwnMemberDisplayNameResult: (String) -> Result<Unit> = { lambdaError() },
) : JoinedRoom, BaseRoom by baseRoom {
    private val sendQueueUpdates = MutableSharedFlow<SendQueueUpdate>(extraBufferCapacity = 10)

    fun givenRoomMembersState(state: RoomMembersState) {
        baseRoom.givenRoomMembersState(state)
    }

    fun givenRoomInfo(roomInfo: RoomInfo) {
        baseRoom.givenRoomInfo(roomInfo)
    }

    override suspend fun createTimeline(createTimelineParams: CreateTimelineParams): Result<Timeline> = simulateLongTask {
        createTimelineResult(createTimelineParams)
    }

    override suspend fun editMessage(
        eventId: EventId,
        body: String,
        htmlBody: String?,
        intentionalMentions: List<IntentionalMention>
    ): Result<Unit> = simulateLongTask {
        editMessageLambda(eventId, body, htmlBody, intentionalMentions)
    }

    override suspend fun typingNotice(isTyping: Boolean): Result<Unit> = simulateLongTask {
        typingNoticeResult(isTyping)
    }

    override suspend fun inviteUserById(id: UserId): Result<Unit> = simulateLongTask {
        inviteUserResult(id)
    }

    override suspend fun updateAvatar(mimeType: String, data: ByteArray): Result<Unit> = simulateLongTask {
        simulateSendMediaProgress(null)
        updateAvatarResult(mimeType, data)
    }

    override suspend fun removeAvatar(): Result<Unit> = simulateLongTask {
        removeAvatarResult()
    }

    override suspend fun updateRoomNotificationSettings(): Result<Unit> = simulateLongTask {
        val notificationSettings = roomNotificationSettingsService.getRoomNotificationSettings(
            roomId = roomId,
            isEncrypted = info().isEncrypted.orFalse(),
            isOneToOne = isDm(),
        ).getOrThrow()
        (roomNotificationSettingsStateFlow as MutableStateFlow).value = RoomNotificationSettingsState.Ready(notificationSettings)
        return Result.success(Unit)
    }

    override suspend fun updateCanonicalAlias(canonicalAlias: RoomAlias?, alternativeAliases: List<RoomAlias>): Result<Unit> = simulateLongTask {
        updateCanonicalAliasResult(canonicalAlias, alternativeAliases)
    }

    override suspend fun updateRoomVisibility(roomVisibility: RoomVisibility): Result<Unit> = simulateLongTask {
        updateRoomVisibilityResult(roomVisibility)
    }

    override suspend fun updateHistoryVisibility(historyVisibility: RoomHistoryVisibility): Result<Unit> = simulateLongTask {
        updateRoomHistoryVisibilityResult(historyVisibility)
    }

    override suspend fun publishRoomAliasInRoomDirectory(roomAlias: RoomAlias): Result<Boolean> = simulateLongTask {
        publishRoomAliasInRoomDirectoryResult(roomAlias)
    }

    override suspend fun removeRoomAliasFromRoomDirectory(roomAlias: RoomAlias): Result<Boolean> = simulateLongTask {
        removeRoomAliasFromRoomDirectoryResult(roomAlias)
    }

    override suspend fun enableEncryption(): Result<Unit> = simulateLongTask {
        enableEncryptionResult().onSuccess {
            baseRoom.givenRoomInfo(info().copy(isEncrypted = true))
            emitSyncUpdate()
        }
    }

    override suspend fun updateJoinRule(joinRule: JoinRule): Result<Unit> = simulateLongTask {
        updateJoinRuleResult(joinRule)
    }

    override suspend fun updateUsersRoles(changes: List<UserRoleChange>): Result<Unit> = simulateLongTask {
        updateUserRoleResult(changes)
    }

    override suspend fun updatePowerLevels(roomPowerLevelsValues: RoomPowerLevelsValues): Result<Unit> = simulateLongTask {
        updatePowerLevelsResult(roomPowerLevelsValues)
    }

    override suspend fun resetPowerLevels(): Result<Unit> = simulateLongTask {
        resetPowerLevelsResult()
    }

    override suspend fun setName(name: String): Result<Unit> = simulateLongTask {
        setNameResult(name)
    }

    override suspend fun setTopic(topic: String): Result<Unit> = simulateLongTask {
        setTopicResult(topic)
    }

    override suspend fun reportContent(eventId: EventId, reason: String, blockUserId: UserId?): Result<Unit> = simulateLongTask {
        reportContentResult(eventId, reason, blockUserId)
    }

    override suspend fun kickUser(userId: UserId, reason: String?): Result<Unit> = simulateLongTask {
        kickUserResult(userId, reason)
    }

    override suspend fun banUser(userId: UserId, reason: String?): Result<Unit> = simulateLongTask {
        banUserResult(userId, reason)
    }

    override suspend fun unbanUser(userId: UserId, reason: String?): Result<Unit> = simulateLongTask {
        unBanUserResult(userId, reason)
    }

    override suspend fun generateWidgetWebViewUrl(
        widgetSettings: MatrixWidgetSettings,
        clientId: String,
        languageTag: String?,
        theme: String?
    ): Result<String> = simulateLongTask {
        generateWidgetWebViewUrlResult(widgetSettings, clientId, languageTag, theme)
    }

    override fun getWidgetDriver(widgetSettings: MatrixWidgetSettings): Result<MatrixWidgetDriver> {
        return getWidgetDriverResult(widgetSettings)
    }

    override suspend fun setSendQueueEnabled(enabled: Boolean) = simulateLongTask {
        setSendQueueEnabledResult(enabled)
    }

    override suspend fun ignoreDeviceTrustAndResend(devices: Map<UserId, List<DeviceId>>, sendHandle: SendHandle): Result<Unit> = simulateLongTask {
        ignoreDeviceTrustAndResendResult(devices, sendHandle)
    }

    override suspend fun withdrawVerificationAndResend(userIds: List<UserId>, sendHandle: SendHandle): Result<Unit> = simulateLongTask {
        withdrawVerificationAndResendResult(userIds, sendHandle)
    }

    override fun subscribeToSendQueueUpdates(): Flow<SendQueueUpdate> {
        return sendQueueUpdates
    }

    override fun subscribeToLiveLocationShares(): Flow<List<LiveLocationShare>> {
        return liveLocationSharesFlow
    }

    override suspend fun startLiveLocationShare(durationMillis: Long): Result<EventId> = simulateLongTask {
        startLiveLocationShareResult(durationMillis).map { AN_EVENT_ID }
    }

    override suspend fun stopLiveLocationShare(): Result<Unit> = simulateLongTask {
        stopLiveLocationShareResult()
    }

    override suspend fun sendLiveLocation(geoUri: String): Result<Unit> = simulateLongTask {
        sendLiveLocationResult(geoUri)
    }

    var sendStickerResult: Result<Unit> = Result.success(Unit)

    override suspend fun sendSticker(body: String, url: String, threadRoot: ThreadId?): Result<EventId> = simulateLongTask {
        sendStickerResult.map { AN_EVENT_ID }
    }

    override suspend fun setOwnMemberDisplayName(displayName: String): Result<Unit> = simulateLongTask {
        setOwnMemberDisplayNameResult(displayName)
    }

    private suspend fun simulateSendMediaProgress(progressCallback: ProgressCallback?) {
        progressCallbackValues.forEach { (current, total) ->
            progressCallback?.onProgress(current, total)
            delay(1)
        }
    }

    fun emitSyncUpdate() {
        (syncUpdateFlow as MutableStateFlow).value = syncUpdateFlow.value + 1
    }

    suspend fun givenSendQueueUpdate(sendQueueUpdate: SendQueueUpdate) {
        sendQueueUpdates.emit(sendQueueUpdate)
    }
}
