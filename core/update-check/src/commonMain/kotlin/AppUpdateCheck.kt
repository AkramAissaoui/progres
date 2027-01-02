import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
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

@Suppress("OPT_IN_USAGE")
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

  init {
    GlobalScope.launch(Dispatchers.IO) { check() }
  }

  suspend fun check() {
    _status.update { UpdateStatus.Checking }
    val result = try {
      val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
      val latestRelease = client.get(url).body<GitHubRelease>()
      println("Latest release: ${latestRelease.tagName}")
      _latestNotes.update { latestRelease.body.orEmpty() }
      _latestTag.update { latestRelease.tagName }
      if (latestRelease.tagName != currentTag) UpdateStatus.Available else UpdateStatus.UpToDate
    } catch (e: Exception) {
      e.printStackTrace()
      UpdateStatus.Unknown
    }
    _status.update { result }
    if (result != UpdateStatus.Unknown) _isThereAnUpdate.update { result == UpdateStatus.Available }
  }
}

enum class UpdateStatus { Checking, Available, UpToDate, Unknown }
