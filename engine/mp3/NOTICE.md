# jump3r 1.0.5

Java port of LAME, distributed under LGPL v2.1 or later. Original notices are retained in the unmodified upstream JAR and source JAR. The accompanying `LGPL-2.1.txt` contains the license text.

Artifacts are from Maven Central, coordinate `de.sciss:jump3r:1.0.5`:

* https://repo.maven.apache.org/maven2/de/sciss/jump3r/1.0.5/
* https://git.iem.at/sciss/jump3r

`jump3r-1.0.5-sources.jar` contains the corresponding unmodified Java source. The application uses only the low-level encoder API. Its desktop `javax.sound.sampled` wrapper is not called on Android.

To modify or replace the library, extract the source JAR, edit the Java sources and compile them with a desktop JDK using `python build_mp3.py <source-directory>`. This produces `.build/mp3-rebuilt.jar`. Replace the `engine/mp3/jump3r-1.0.5.jar` build input with that JAR (or point the application build to it), and rebuild the APK. Keep the modified source and license with the distribution. The Android application is compiled against the separate library JAR before D8 conversion, so recipients can rebuild with a modified library. The application's own source and build scripts must be available to recipients for relinking.
