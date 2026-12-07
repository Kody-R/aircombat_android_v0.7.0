package aircombat
import java.io.File
import kotlin.test.Test
class DomainTest { @Test fun transferAndCareerParity() { val here=File(System.getProperty("user.dir"));Verification.run(if(File(here,"app").exists())here else here.parentFile) } }
