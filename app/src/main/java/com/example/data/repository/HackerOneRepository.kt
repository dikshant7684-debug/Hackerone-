package com.example.data.repository

import com.example.data.local.BountyPulseDao
import com.example.data.local.HacktivityEntity
import com.example.data.local.MonitorPreferences
import com.example.data.local.NotificationAlertEntity
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProgramEntity
import com.example.data.remote.BountyTargetProgramDto
import com.example.data.remote.NetworkModule
import com.example.data.remote.ScopeAssetDto
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class SyncResult(
    val totalPrograms: Int,
    val newCompaniesDetected: Int,
    val scopeUpdatesDetected: Int,
    val hacktivitySynced: Int,
    val newAlertsToNotify: List<NotificationAlertEntity>,
    val skippedFullDownload: Boolean = false,
    val hacktivityWarning: String? = null
)

class HackerOneRepository(
    private val dao: BountyPulseDao,
    private val preferencesRepository: PreferencesRepository
) {
    private val syncMutex = Mutex()
    private val scopeListType = Types.newParameterizedType(List::class.java, ScopeAssetDto::class.java)
    private val scopeAdapter = NetworkModule.moshi.adapter<List<ScopeAssetDto>>(scopeListType)

    val programsFlow: Flow<List<ProgramEntity>> = dao.observeAllPrograms()
    val alertsFlow: Flow<List<NotificationAlertEntity>> = dao.observeAlerts()
    val unreadAlertCountFlow: Flow<Int> = dao.observeUnreadAlertCount()
    val hacktivityFlow: Flow<List<HacktivityEntity>> = dao.observeHacktivity()
    val preferencesFlow: Flow<MonitorPreferences> = preferencesRepository.preferencesFlow

    fun observeProgram(handle: String): Flow<ProgramEntity?> = dao.observeProgram(handle)

    fun parseScopes(json: String): List<ScopeAssetDto> {
        if (json.isBlank()) return emptyList()
        return runCatching { scopeAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())
    }

    suspend fun toggleWatchlist(handle: String) = withContext(Dispatchers.IO) {
        val current = dao.getProgram(handle) ?: return@withContext
        dao.setWatchlisted(handle, !current.isWatchlisted)
    }

    suspend fun markAlertRead(id: String) = withContext(Dispatchers.IO) {
        dao.markAlertRead(id)
    }

    suspend fun markAllAlertsRead() = withContext(Dispatchers.IO) {
        dao.markAllAlertsRead()
    }

    suspend fun clearAlerts() = withContext(Dispatchers.IO) {
        dao.clearAlerts()
    }

    suspend fun resetAndResync(): Result<SyncResult> = withContext(Dispatchers.IO) {
        dao.clearPrograms()
        dao.clearHacktivity()
        syncAll(fromBackground = false, lightweightCheck = false)
    }

    suspend fun syncAll(
        fromBackground: Boolean = false,
        lightweightCheck: Boolean = false
    ): Result<SyncResult> = withContext(Dispatchers.IO) {
        syncMutex.withLock {
            runCatching {
                val now = System.currentTimeMillis()
                val prefs = preferencesRepository.getSnapshot()

                val commits = runCatching { NetworkModule.gitHubApi.fetchRecentCommits(perPage = 12) }
                    .getOrDefault(emptyList())
                val latestCommitSha = commits.firstOrNull()?.sha.orEmpty()
                val latestCommitEpoch = commits.firstOrNull()?.commit?.author?.date?.let(::parseIsoTimestamp) ?: now

                val existingPrograms = dao.getAllProgramsSnapshot()
                val canSkipFullDownload = lightweightCheck &&
                    existingPrograms.isNotEmpty() &&
                    latestCommitSha.isNotBlank() &&
                    latestCommitSha == prefs.lastCommitSha

                val generatedAlerts = mutableListOf<NotificationAlertEntity>()
                var newCompanyCount = 0
                var scopeUpdateCount = 0
                var totalPrograms = existingPrograms.size

                if (!canSkipFullDownload) {
                    val latestPrograms = NetworkModule.gitHubApi.fetchProgramsJson(NetworkModule.HACKERONE_RAW_LATEST)
                    val existingMap = existingPrograms.associateBy { it.handle }

                    val entitiesToUpsert = if (existingPrograms.isEmpty()) {
                        val baselineSha = commits.getOrNull(minOf(10, commits.lastIndex))?.sha
                        val baselineHandles = if (!baselineSha.isNullOrBlank() && baselineSha != latestCommitSha) {
                            runCatching {
                                NetworkModule.gitHubApi.fetchProgramsJson(NetworkModule.rawCommitUrl(baselineSha))
                                    .map { it.handle }
                                    .toSet()
                            }.getOrDefault(emptySet())
                        } else {
                            emptySet()
                        }

                        latestPrograms.map { dto ->
                            val isNewlyLaunched = baselineHandles.isNotEmpty() && dto.handle !in baselineHandles
                            if (isNewlyLaunched) {
                                newCompanyCount++
                                val shouldNotify = prefs.notifyNewCompanies &&
                                    (!prefs.notifyBountyOnly || (dto.offersBounties == true))
                                if (shouldNotify) {
                                    generatedAlerts.add(buildNewCompanyAlert(dto, latestCommitEpoch))
                                }
                            }
                            dto.toEntity(
                                firstSeenAt = if (isNewlyLaunched) latestCommitEpoch else now - 86_400_000L * 30L,
                                isNew = isNewlyLaunched,
                                isWatchlisted = false,
                                lastUpdatedAt = now
                            )
                        }
                    } else {
                        latestPrograms.map { dto ->
                            val existing = existingMap[dto.handle]
                            if (existing == null) {
                                newCompanyCount++
                                val shouldNotify = prefs.notifyNewCompanies &&
                                    (!prefs.notifyBountyOnly || (dto.offersBounties == true))
                                if (shouldNotify) {
                                    generatedAlerts.add(buildNewCompanyAlert(dto, now))
                                }
                                dto.toEntity(
                                    firstSeenAt = now,
                                    isNew = true,
                                    isWatchlisted = false,
                                    lastUpdatedAt = now
                                )
                            } else {
                                val oldScopes = parseScopes(existing.inScopeJson).map { it.assetIdentifier }.toSet()
                                val newInScope = dto.targets?.inScope.orEmpty()
                                val addedAssets = newInScope.filter { it.assetIdentifier !in oldScopes }

                                if (addedAssets.isNotEmpty() && existing.isWatchlisted && prefs.notifyWatchlistScope) {
                                    scopeUpdateCount++
                                    val preview = addedAssets.take(2).joinToString(", ") { it.assetIdentifier }
                                    val extra = if (addedAssets.size > 2) " +${addedAssets.size - 2} more" else ""
                                    generatedAlerts.add(
                                        NotificationAlertEntity(
                                            id = "scope:${dto.handle}:${addedAssets.first().assetIdentifier.hashCode()}:$now",
                                            type = "SCOPE_UPDATE",
                                            title = "${dto.name} expanded scope",
                                            message = "Added ${addedAssets.size} in-scope asset(s): $preview$extra",
                                            programHandle = dto.handle,
                                            programName = dto.name,
                                            severity = addedAssets.firstOrNull()?.maxSeverity,
                                            targetUrl = dto.url ?: "https://hackerone.com/${dto.handle}",
                                            createdAt = now,
                                            isRead = false
                                        )
                                    )
                                }

                                val keepNew = existing.isNew && (now - existing.firstSeenAt) < 7L * 86_400_000L
                                dto.toEntity(
                                    firstSeenAt = existing.firstSeenAt,
                                    isNew = keepNew,
                                    isWatchlisted = existing.isWatchlisted,
                                    lastUpdatedAt = now
                                )
                            }
                        }
                    }

                    dao.upsertPrograms(entitiesToUpsert)
                    totalPrograms = entitiesToUpsert.size
                }

                // Always poll HackerOne Hacktivity GraphQL feed on every real-time tick
                var hacktivityCount = 0
                var hacktivityWarning: String? = null
                val existingHacktivityIds = dao.getHacktivityIds().toSet()

                val hacktivityResult = runCatching {
                    NetworkModule.hackerOneApi.fetchHacktivity(NetworkModule.buildHacktivityRequest(25))
                }
                hacktivityResult.onSuccess { response ->
                    val nodes = response.data?.hacktivityItems?.nodes.orEmpty()
                    val entities = nodes.mapNotNull { node ->
                        val report = node.report ?: return@mapNotNull null
                        val id = report.id ?: node.id ?: return@mapNotNull null
                        val title = report.title?.takeIf { it.isNotBlank() } ?: "Disclosed Report #$id"
                        val teamHandle = report.team?.handle.orEmpty()
                        val teamName = report.team?.name?.takeIf { it.isNotBlank() } ?: teamHandle.ifBlank { "HackerOne" }
                        val disclosed = report.disclosedAt.orEmpty()
                        val epoch = parseIsoTimestamp(disclosed) ?: now
                        val severity = report.severityRating?.lowercase(Locale.US) ?: "none"
                        val reportUrl = report.url?.let {
                            if (it.startsWith("http")) it else "https://hackerone.com$it"
                        } ?: "https://hackerone.com/hacktivity"

                        HacktivityEntity(
                            id = id,
                            title = title,
                            teamHandle = teamHandle,
                            teamName = teamName,
                            severityRating = severity,
                            substate = report.substate?.lowercase(Locale.US) ?: "disclosed",
                            url = reportUrl,
                            disclosedAt = disclosed,
                            disclosedEpoch = epoch
                        )
                    }

                    if (entities.isNotEmpty()) {
                        dao.upsertHacktivity(entities)
                        hacktivityCount = entities.size

                        val freshHighSeverity = entities.filter { item ->
                            item.id !in existingHacktivityIds &&
                                (item.severityRating == "critical" || item.severityRating == "high")
                        }

                        val alertsFromHacktivity = if (existingHacktivityIds.isEmpty()) {
                            freshHighSeverity.take(3)
                        } else {
                            freshHighSeverity
                        }

                        if (prefs.notifyHacktivityHigh) {
                            alertsFromHacktivity.forEach { item ->
                                generatedAlerts.add(
                                    NotificationAlertEntity(
                                        id = "hacktivity:${item.id}",
                                        type = "HACKTIVITY",
                                        title = "${item.severityRating.uppercase(Locale.US)} disclosure at ${item.teamName}",
                                        message = item.title,
                                        programHandle = item.teamHandle,
                                        programName = item.teamName,
                                        severity = item.severityRating,
                                        targetUrl = item.url,
                                        createdAt = item.disclosedEpoch,
                                        isRead = false
                                    )
                                )
                            }
                        }
                    }
                }.onFailure { err ->
                    hacktivityWarning = err.localizedMessage ?: "Hacktivity feed temporarily unavailable"
                }

                val insertedRowIds = if (generatedAlerts.isNotEmpty()) {
                    dao.insertAlertsIgnore(generatedAlerts)
                } else {
                    emptyList()
                }

                val newlyInsertedAlerts = generatedAlerts.filterIndexed { index, _ ->
                    insertedRowIds.getOrNull(index)?.let { it != -1L } == true
                }

                val summary = buildString {
                    append("$totalPrograms programs tracked")
                    if (newCompanyCount > 0) append(" • $newCompanyCount new")
                    if (scopeUpdateCount > 0) append(" • $scopeUpdateCount scope updates")
                    if (hacktivityCount > 0) append(" • $hacktivityCount disclosures")
                }
                preferencesRepository.updateSyncMetadata(now, summary, latestCommitSha)

                SyncResult(
                    totalPrograms = totalPrograms,
                    newCompaniesDetected = newCompanyCount,
                    scopeUpdatesDetected = scopeUpdateCount,
                    hacktivitySynced = hacktivityCount,
                    newAlertsToNotify = if (fromBackground || existingPrograms.isNotEmpty()) newlyInsertedAlerts else emptyList(),
                    skippedFullDownload = canSkipFullDownload,
                    hacktivityWarning = hacktivityWarning
                )
            }
        }
    }

    private fun buildNewCompanyAlert(dto: BountyTargetProgramDto, timestamp: Long): NotificationAlertEntity {
        val rewardLabel = when {
            dto.offersBounties == true -> "Paid Bounty"
            dto.offersSwag == true -> "Swag Rewards"
            else -> "VDP"
        }
        val inScopeCount = dto.targets?.inScope?.size ?: 0
        return NotificationAlertEntity(
            id = "new_company:${dto.handle}",
            type = "NEW_COMPANY",
            title = "New on HackerOne: ${dto.name}",
            message = "$rewardLabel program launched with $inScopeCount in-scope asset(s).",
            programHandle = dto.handle,
            programName = dto.name,
            severity = if (dto.offersBounties == true) "bounty" else "vdp",
            targetUrl = dto.url ?: "https://hackerone.com/${dto.handle}",
            createdAt = timestamp,
            isRead = false
        )
    }

    private fun BountyTargetProgramDto.toEntity(
        firstSeenAt: Long,
        isNew: Boolean,
        isWatchlisted: Boolean,
        lastUpdatedAt: Long
    ): ProgramEntity {
        val inScopeList = targets?.inScope.orEmpty()
        val outOfScopeList = targets?.outOfScope.orEmpty()
        return ProgramEntity(
            handle = handle,
            programId = id ?: 0L,
            name = name.ifBlank { handle },
            url = url ?: "https://hackerone.com/$handle",
            website = website.orEmpty(),
            submissionState = submissionState ?: "open",
            offersBounties = offersBounties == true,
            offersSwag = offersSwag == true,
            managedProgram = managedProgram == true,
            responseEfficiency = responseEfficiencyPercentage,
            avgFirstResponseSeconds = avgFirstResponse,
            avgBountyAwardedSeconds = avgBountyAwarded,
            inScopeCount = inScopeList.size,
            outOfScopeCount = outOfScopeList.size,
            inScopeJson = scopeAdapter.toJson(inScopeList),
            outOfScopeJson = scopeAdapter.toJson(outOfScopeList),
            firstSeenAt = firstSeenAt,
            isNew = isNew,
            isWatchlisted = isWatchlisted,
            lastUpdatedAt = lastUpdatedAt
        )
    }

    private fun parseIsoTimestamp(iso: String): Long? {
        if (iso.isBlank()) return null
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss.SSSX",
            "yyyy-MM-dd'T'HH:mm:ssX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(pattern, Locale.US).apply {
                    timeZone = TimeZone.getTimeZone("UTC")
                }.parse(iso)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }
}
