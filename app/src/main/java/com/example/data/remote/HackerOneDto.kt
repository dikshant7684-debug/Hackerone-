package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class BountyTargetProgramDto(
    val id: Long? = null,
    val handle: String,
    val name: String,
    val url: String? = null,
    val website: String? = null,
    @Json(name = "submission_state") val submissionState: String? = null,
    @Json(name = "offers_bounties") val offersBounties: Boolean? = null,
    @Json(name = "offers_swag") val offersSwag: Boolean? = null,
    @Json(name = "managed_program") val managedProgram: Boolean? = null,
    @Json(name = "allows_bounty_splitting") val allowsBountySplitting: Boolean? = null,
    @Json(name = "response_efficiency_percentage") val responseEfficiencyPercentage: Int? = null,
    @Json(name = "average_time_to_first_program_response") val avgFirstResponse: Double? = null,
    @Json(name = "average_time_to_bounty_awarded") val avgBountyAwarded: Double? = null,
    @Json(name = "average_time_to_report_resolved") val avgReportResolved: Double? = null,
    val targets: TargetsDto? = null
)

@JsonClass(generateAdapter = true)
data class TargetsDto(
    @Json(name = "in_scope") val inScope: List<ScopeAssetDto> = emptyList(),
    @Json(name = "out_of_scope") val outOfScope: List<ScopeAssetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ScopeAssetDto(
    @Json(name = "asset_identifier") val assetIdentifier: String = "",
    @Json(name = "asset_type") val assetType: String = "",
    val instruction: String? = null,
    @Json(name = "max_severity") val maxSeverity: String? = null,
    @Json(name = "eligible_for_bounty") val eligibleForBounty: Boolean? = null,
    @Json(name = "eligible_for_submission") val eligibleForSubmission: Boolean? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitDto(
    val sha: String,
    val commit: GitHubCommitDetailDto
)

@JsonClass(generateAdapter = true)
data class GitHubCommitDetailDto(
    val message: String,
    val author: GitHubCommitAuthorDto? = null
)

@JsonClass(generateAdapter = true)
data class GitHubCommitAuthorDto(
    val date: String? = null
)

@JsonClass(generateAdapter = true)
data class GraphQlRequest(
    val operationName: String,
    val variables: HacktivityVariables,
    val query: String
)

@JsonClass(generateAdapter = true)
data class HacktivityVariables(
    val querystring: String = "",
    val count: Int = 25,
    val orderBy: HacktivityOrderBy = HacktivityOrderBy(),
    val where: HacktivityWhere = HacktivityWhere()
)

@JsonClass(generateAdapter = true)
data class HacktivityOrderBy(
    val field: String = "latest_disclosed_at",
    val direction: String = "DESC"
)

@JsonClass(generateAdapter = true)
data class HacktivityWhere(
    val report: HacktivityReportFilter = HacktivityReportFilter()
)

@JsonClass(generateAdapter = true)
data class HacktivityReportFilter(
    @Json(name = "disclosed_at") val disclosedAt: NullFilter = NullFilter()
)

@JsonClass(generateAdapter = true)
data class NullFilter(
    @Json(name = "_is_null") val isNull: Boolean = false
)

@JsonClass(generateAdapter = true)
data class HacktivityResponseDto(
    val data: HacktivityDataDto? = null
)

@JsonClass(generateAdapter = true)
data class HacktivityDataDto(
    @Json(name = "hacktivity_items") val hacktivityItems: HacktivityConnectionDto? = null
)

@JsonClass(generateAdapter = true)
data class HacktivityConnectionDto(
    val nodes: List<HacktivityNodeDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class HacktivityNodeDto(
    @Json(name = "__typename") val typeName: String? = null,
    val id: String? = null,
    val report: HacktivityReportDto? = null
)

@JsonClass(generateAdapter = true)
data class HacktivityReportDto(
    val id: String? = null,
    val title: String? = null,
    val substate: String? = null,
    @Json(name = "severity_rating") val severityRating: String? = null,
    val url: String? = null,
    @Json(name = "disclosed_at") val disclosedAt: String? = null,
    val team: HacktivityTeamDto? = null
)

@JsonClass(generateAdapter = true)
data class HacktivityTeamDto(
    val handle: String? = null,
    val name: String? = null
)
