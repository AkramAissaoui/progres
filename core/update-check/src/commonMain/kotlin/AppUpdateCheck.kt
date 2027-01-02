import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.coroutines.Dispatchers
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class GitHubRelease(
  @SerialName("tag_name")
  val tagName: String,
  val body: String? = null,
)

private val BUILD_TAG = Regex("build-(\\d+)")

/** Builds are compared by number, so an older release is never offered as an update. */
internal fun isNewer(latest: String, current: String): Boolean {
  val new = BUILD_TAG.matchEntire(latest.trim())?.groupValues?.get(1)?.toLongOrNull()
  val old = BUILD_TAG.matchEntire(current.trim())?.groupValues?.get(1)?.toLongOrNull()
  return if (new != null && old != null) new > old else latest.isNotBlank() && latest.trim() != current.trim()
}

class AppUpdateCheck(
  private val client: HttpClient,
  private val currentTag: String,
  private val owner: String,
  private val repo: String,
) {
  private val _isThereAnUpdate = MutableStateFlow(false)
  val isThereAnUpdate = _isThereAnUpdate.asStateFlow()

  private val _latestTag = MutableStateFlow("")
  val latestTag = _latestTag.asStateFlow()

  private val _latestNotes = MutableStateFlow("")
  val latestNotes = _latestNotes.asStateFlow()

  private val _status = MutableStateFlow(UpdateStatus.Checking)
  val status = _status.asStateFlow()

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  init {
    scope.launch { check() }
  }

  suspend fun check() {
    _status.update { UpdateStatus.Checking }
    val result = try {
      val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
      val latestRelease = client.get(url).body<GitHubRelease>()
      println("Latest release: ${latestRelease.tagName}")
      _latestNotes.update { latestRelease.body.orEmpty() }
      _latestTag.update { latestRelease.tagName }
      if (isNewer(latestRelease.tagName, currentTag)) UpdateStatus.Available else UpdateStatus.UpToDate
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      e.printStackTrace()
      UpdateStatus.Unknown
    }
    _status.update { result }
    if (result != UpdateStatus.Unknown) _isThereAnUpdate.update { result == UpdateStatus.Available }
  }
}

enum class UpdateStatus { Checking, Available, UpToDate, Unknown }
