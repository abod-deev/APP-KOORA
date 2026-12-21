package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.remote.ArabicFootballTranslator
import com.example.data.remote.LeagueCatalog
import com.example.domain.model.FavoriteTeamInfo
import com.example.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "malaeb_prefs")

@Serializable
private data class FavoriteTeamPayload(
  val id: String,
  val arabicName: String,
  val logoUrl: String? = null,
)

class UserPreferencesRepository internal constructor(
  private val dataStore: DataStore<Preferences>,
) {

  constructor(context: Context) : this(context.dataStore)

  private val json = Json { ignoreUnknownKeys = true }

  private object Keys {
    val HIDDEN_LEAGUES = stringSetPreferencesKey("hidden_leagues")
    val FAVORITE_TEAMS = stringSetPreferencesKey("favorite_teams")
    val FAVORITE_TEAMS_META = stringSetPreferencesKey("favorite_teams_meta")
    val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
    val LEAGUE_ORDER = stringPreferencesKey("league_order")
    // Legacy keys preserved for backward compatibility migration
    val DARK_MODE_SET = booleanPreferencesKey("dark_mode_set")
    val DARK_MODE_VALUE = booleanPreferencesKey("dark_mode_value")
  }

  val hiddenLeaguesFlow: Flow<Set<String>> = dataStore.data.map { prefs ->
    val raw = prefs[Keys.HIDDEN_LEAGUES] ?: emptySet()
    raw.mapTo(LinkedHashSet()) { LeagueCatalog.canonicalSlugOrSelf(it) }
      .filterTo(LinkedHashSet()) { it.isNotBlank() }
  }

  val favoriteTeamsFlow: Flow<Set<String>> = dataStore.data.map { prefs ->
    prefs[Keys.FAVORITE_TEAMS] ?: emptySet()
  }

  val favoriteTeamMetaFlow: Flow<Map<String, FavoriteTeamInfo>> = dataStore.data.map { prefs ->
    decodeFavoriteMeta(prefs[Keys.FAVORITE_TEAMS_META].orEmpty())
  }

  val themePreferenceFlow: Flow<ThemePreference> = dataStore.data.map { prefs ->
    val stored = prefs[Keys.THEME_PREFERENCE]
    if (stored != null) {
      runCatching { ThemePreference.valueOf(stored) }.getOrDefault(ThemePreference.SYSTEM)
    } else if (prefs[Keys.DARK_MODE_SET] == true) {
      if (prefs[Keys.DARK_MODE_VALUE] == true) ThemePreference.DARK else ThemePreference.LIGHT
    } else {
      ThemePreference.SYSTEM
    }
  }

  val leagueOrderFlow: Flow<List<String>> = dataStore.data.map { prefs ->
    decodeStringList(prefs[Keys.LEAGUE_ORDER])
  }

  suspend fun toggleFavoriteTeam(
    teamId: String,
    arabicName: String? = null,
    logoUrl: String? = null,
  ) {
    if (teamId.isBlank()) return
    dataStore.edit { prefs ->
      val current = prefs[Keys.FAVORITE_TEAMS] ?: emptySet()
      val metaMap = decodeFavoriteMeta(prefs[Keys.FAVORITE_TEAMS_META].orEmpty()).toMutableMap()
      if (teamId in current) {
        prefs[Keys.FAVORITE_TEAMS] = current - teamId
        metaMap.remove(teamId)
      } else {
        prefs[Keys.FAVORITE_TEAMS] = current + teamId
        val cleanName = arabicName?.trim()?.takeIf { it.isNotBlank() && it != "فريق مفضل" }
          ?.let { ArabicFootballTranslator.translateTeamName(it, null) }
        if (cleanName != null) {
          metaMap[teamId] = FavoriteTeamInfo(
            id = teamId,
            arabicName = cleanName,
            logoUrl = logoUrl?.takeIf { it.isNotBlank() } ?: metaMap[teamId]?.logoUrl,
          )
        }
      }
      prefs[Keys.FAVORITE_TEAMS_META] = encodeFavoriteMeta(metaMap)
    }
  }

  suspend fun cacheFavoriteTeamsMeta(items: List<FavoriteTeamInfo>) {
    if (items.isEmpty()) return
    dataStore.edit { prefs ->
      val favIds = prefs[Keys.FAVORITE_TEAMS] ?: emptySet()
      val metaMap = decodeFavoriteMeta(prefs[Keys.FAVORITE_TEAMS_META].orEmpty()).toMutableMap()
      var changed = false
      items.forEach { item ->
        val cleanArabicName = ArabicFootballTranslator.translateTeamName(item.arabicName, null)
        if (item.id in favIds && cleanArabicName.isNotBlank() && cleanArabicName != "فريق مفضل") {
          val existing = metaMap[item.id]
          val resolvedLogo = item.logoUrl?.takeIf { it.isNotBlank() } ?: existing?.logoUrl
          if (existing == null || existing.arabicName != cleanArabicName || existing.logoUrl != resolvedLogo) {
            metaMap[item.id] = FavoriteTeamInfo(
              id = item.id,
              arabicName = cleanArabicName,
              logoUrl = resolvedLogo,
            )
            changed = true
          }
        }
      }
      if (changed) {
        prefs[Keys.FAVORITE_TEAMS_META] = encodeFavoriteMeta(metaMap)
      }
    }
  }

  private fun decodeFavoriteMeta(rawSet: Set<String>): Map<String, FavoriteTeamInfo> {
    if (rawSet.isEmpty()) return emptyMap()
    val result = LinkedHashMap<String, FavoriteTeamInfo>(rawSet.size)
    rawSet.forEach { encoded ->
      runCatching {
        val payload = json.decodeFromString<FavoriteTeamPayload>(encoded)
        if (payload.id.isNotBlank() && payload.arabicName.isNotBlank()) {
          val cleanedName = ArabicFootballTranslator.sanitizeTeamDisplayName(payload.arabicName)
          result[payload.id] = FavoriteTeamInfo(
            id = payload.id,
            arabicName = cleanedName,
            logoUrl = payload.logoUrl,
          )
        }
      }
    }
    return result
  }

  private fun encodeFavoriteMeta(metaMap: Map<String, FavoriteTeamInfo>): Set<String> {
    return metaMap.values.mapTo(LinkedHashSet(metaMap.size)) { info ->
      json.encodeToString(
        FavoriteTeamPayload(
          id = info.id,
          arabicName = info.arabicName,
          logoUrl = info.logoUrl,
        ),
      )
    }
  }

  suspend fun setLeagueVisible(leagueSlug: String, visible: Boolean) {
    val canonical = LeagueCatalog.canonicalSlugOrSelf(leagueSlug)
    if (canonical.isBlank()) return
    dataStore.edit { prefs ->
      val current = (prefs[Keys.HIDDEN_LEAGUES] ?: emptySet())
        .map { LeagueCatalog.canonicalSlugOrSelf(it) }
        .filter { it.isNotBlank() }
        .toSet()
      prefs[Keys.HIDDEN_LEAGUES] = if (visible) {
        current - canonical
      } else {
        current + canonical
      }
    }
  }

  suspend fun setHiddenLeagues(hiddenSlugs: Set<String>) {
    val canonicalHidden = hiddenSlugs
      .map { LeagueCatalog.canonicalSlugOrSelf(it) }
      .filter { it.isNotBlank() }
      .toSet()
    dataStore.edit { prefs ->
      prefs[Keys.HIDDEN_LEAGUES] = canonicalHidden
    }
  }

  suspend fun showAllLeagues() {
    dataStore.edit { prefs ->
      prefs[Keys.HIDDEN_LEAGUES] = emptySet()
    }
  }

  suspend fun setThemePreference(preference: ThemePreference) {
    dataStore.edit { prefs ->
      prefs[Keys.THEME_PREFERENCE] = preference.name
      prefs[Keys.DARK_MODE_SET] = preference != ThemePreference.SYSTEM
      prefs[Keys.DARK_MODE_VALUE] = preference == ThemePreference.DARK
    }
  }

  suspend fun saveLeagueOrder(orderedSlugs: List<String>) {
    val sanitized = orderedSlugs
      .map { LeagueCatalog.canonicalSlugOrSelf(it) }
      .filter { it.isNotEmpty() }
      .distinct()
    dataStore.edit { prefs ->
      if (sanitized.isEmpty()) {
        prefs.remove(Keys.LEAGUE_ORDER)
      } else {
        prefs[Keys.LEAGUE_ORDER] = json.encodeToString(sanitized)
      }
    }
  }

  suspend fun resetLeagueOrder() {
    dataStore.edit { prefs ->
      prefs.remove(Keys.LEAGUE_ORDER)
    }
  }

  private fun decodeStringList(rawJson: String?): List<String> {
    if (rawJson.isNullOrBlank()) return emptyList()
    return runCatching {
      json.decodeFromString<List<String>>(rawJson)
        .map { LeagueCatalog.canonicalSlugOrSelf(it) }
        .filter { it.isNotEmpty() }
        .distinct()
    }.getOrDefault(emptyList())
  }
}
