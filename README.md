## Welcome to Blazegraph 3 ##

Blazegraph 3 is a new beginning for the Blazegraph project, distinguished from
the original, archived Blazegraph version. The code retains the logic and
capabilities of its predecessor and is now maintained by a new group of
maintainers. Associated libraries have been updated for this release.

The project owes a continuing debt to the original developers whose work made
this release possible.

Blazegraph is a high-performance graph database supporting Blueprints and
RDF/SPARQL APIs. It supports up to 50 billion edges on a single machine and
powers the Wikimedia Foundation's [Wikidata Query Service](https://query.wikidata.org/).

This software is provided on an "AS IS" basis, without warranties of any kind.

The [historical release notes](bigdata/src/releases) describe the original
Blazegraph releases. For Blazegraph 3 issues and help, use
[GitHub Issues](https://github.com/ChipChopChippy/blazegraph/issues).

The inherited [security reporting policy](Security.md) refers to the original
project's contact; its availability for Blazegraph 3 has not been verified.

### Quick Start with the Executable Jar ###
See [Building the code](#building-the-code) for instructions to build and run
the standalone executable JAR.

### Deploying in Production ###
Blazegraph is designed to be easy to use and get started. It ships without SSL or authentication by default for this reason. For production deployments, we _strongly_ recommend you enable SSL, authentication, and appropriate network configurations. There are some helpful links below to enable you to do this. 

#### Enabling TLS support ####
Use TLS for production traffic, either at a reverse proxy or in the web
container. The standalone [jetty.xml](blazegraph-jar/src/main/resources/jetty.xml)
contains a historical HTTPS example; review and adapt it for the Jetty version
in use rather than enabling it unchanged. See the [Jetty 12.1 HTTPS
documentation](https://jetty.org/docs/jetty/12.1/operations-guide/protocols/index.html#https).

#### Configuring authentication ####
By default, Blazegraph ships without authentication enabled. Configure
authentication in the web container or at a reverse proxy before deploying to
production.

The Blazegraph namespace feature for multi-tenancy does not provide security
isolation. Users that can access the base URI of the server can access any of
the available namespaces. Restrict access through authentication and
authorization rules, including rules for specific namespace URIs such as
`/blazegraph/namespace/NAMESPACE/sparql`.

There are three basic options:

1. **Jetty:** Consult the [Jetty 12.1 security guide](https://jetty.org/docs/jetty/12.1/programming-guide/security/index.html).
   The bundled [jetty.xml](blazegraph-jar/src/main/resources/jetty.xml),
   [realm.properties](blazegraph-jar/src/main/resources/realm.properties), and
   [web.xml](bigdata-war-html/src/main/webapp/WEB-INF/web.xml) contain
   historical authentication examples; adapt and verify them for the deployed
   Jetty version.
2. **Tomcat:** Configure a [Tomcat 11 Realm](https://tomcat.apache.org/tomcat-11.0-doc/realm-howto.html)
   and appropriate web application security constraints.
3. **Reverse proxy:** Configure authentication and TLS at a reverse proxy, such
   as [NGINX](https://nginx.org/en/docs/http/ngx_http_auth_basic_module.html)
   or [Apache HTTP Server](https://httpd.apache.org/docs/2.4/howto/reverse_proxy.html),
   and prevent direct untrusted access to the backend.

##### Mitigating Cross-Site Request Forgery (CSRF) #####
If you enable authentication and expose the Blazegraph workbench, take steps to
protect against CSRF. Tomcat 11 provides a [CSRF filter for REST
APIs](https://tomcat.apache.org/tomcat-11.0-doc/config/filter.html#CSRF_Prevention_Filter_for_REST_APIs);
configure and test protection for the endpoints and clients you use. Session
renewal on authentication alone does not provide CSRF protection.

### Building the code ###
As a quick start, run `mvn install -DskipTests` or the utility script `./scripts/mavenInstall.sh `.

Blazegraph 3 requires JDK 25 or later to build and run the server. Java
libraries are compiled for Java 21 so that Java 21 clients can use them.
Legacy Log4j 1.x API calls are bridged to Log4j 2; the Log4j 1.x socket server,
JMS appender and JDBC appender are no longer included.
The Rexster integration no longer bundles Jersey's legacy JSON provider or
Jackson 1.x; applications relying on that provider must migrate their JSON
integration.

The executable still includes Commons Collections 3.2.2, whose `SetUniqueList`
can recurse indefinitely when a list is added to itself (Sonatype
`sonatype-2024-3350`). Avoid passing untrusted self-referential collections to
that API. Log4j's serialization filters are not a security boundary: do not
deserialize untrusted Java-serialized log events (`sonatype-2026-006746`).
The JSON-LD provider enforces Parsson's default limit of 15 million
parser-consumed characters per JSON document; oversized documents are rejected.

To build the standalone executable JAR, run
`mvn -PDeployment -pl blazegraph-jar -am package -DskipTests`. Start it with
`java -jar blazegraph-jar/target/blazegraph-jar-3.0.2-SNAPSHOT.jar` and open
`http://localhost:9999/blazegraph/`. The build skips tests and uses the current
snapshot version; it is not a published release.

#### Experimental virtual-thread request dispatch ####

The standalone executable JAR can opt into Jetty virtual-thread request dispatch:

```
java -Dblazegraph.virtualThreads.enabled=true -jar blazegraph-jar/target/blazegraph-jar-3.0.2-SNAPSHOT.jar
```

This is disabled by default; omit the property or set it to `false` to roll back.
It applies to the standalone JAR, not external WAR containers. The Jetty
platform-thread pool and the separate query executor remain in place. Custom
Jetty configurations must use a `QueuedThreadPool` without an existing virtual
threads executor when the flag is enabled. To bound
HTTP work in this mode, the following JVM properties control Jetty's request
admission handler:

| Property | Default | Meaning |
| --- | --- | --- |
| `blazegraph.virtualThreads.maxRequests` | `64` | Maximum concurrent requests; must be positive. |
| `blazegraph.virtualThreads.maxQueuedRequests` | `64` | Maximum suspended requests; zero rejects excess requests immediately. |
| `blazegraph.virtualThreads.queueTimeoutMillis` | `30000` | Maximum queue wait in milliseconds; must be positive. |

Requests exceeding the queue limit or timeout receive HTTP 503. These bounds
apply only when the flag is enabled; configure them for the workload and
available resources. The feature is experimental: benchmark it against the
platform-thread mode, including a tuned Jetty pool, before enabling it in
production. It does not increase the query executor's concurrency limit.
Compare both modes on the same JDK, data and hardware, with the same query
concurrency and comparable request admission limits. Include short queries,
expensive joins, disk-heavy reads and slow clients at increasing concurrency;
measure successful throughput, p95/p99 latency, rejections, memory, CPU and
thread counts. Use an isolated test database and repeat runs after warmup.

##### Virtual-thread benchmark results #####

On 26 November 2026, the standalone server was benchmarked on Windows 11 with
Oracle JDK 27.0.1.1 and an Intel Core i7-7700HQ (4 cores, 8 logical processors).
Both modes used a 16-thread query executor and a synthetic, warm dataset of
10,000 entities and 30,000 triples. The load generator and both server
processes ran on the same machine; only one server was under load at a time.

The table reports median successful requests per second and the median of the
per-trial p95 latencies, from three trials per case. Each trial ran for at
least eight seconds after a five-second warmup, including time to finish
in-flight requests. Slow-streaming clients read responses in 2 KiB chunks
with a 2 ms delay between reads. No request errors were observed.

| Workload | Concurrent clients | Platform req/s | Platform p95 | Virtual req/s | Virtual p95 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Lookup | 8 | 304.6 | 31 ms | 306.8 | 33 ms |
| Lookup | 48 | 311.0 | 170 ms | 302.1 | 171 ms |
| Join | 8 | 313.7 | 30 ms | 314.9 | 30 ms |
| Join | 48 | 307.4 | 183 ms | 311.1 | 167 ms |
| Slow streaming | 8 | 7.7 | 1,089 ms | 8.0 | 1,022 ms |
| Slow streaming | 48 | 31.0 | 1,708 ms | 30.0 | 1,825 ms |
| Lookup, tuned pool | 96 | 302.7 | 341 ms | 303.4 | 346 ms |
| Slow streaming, tuned pool | 96 | 66.4 | 1,530 ms | 64.6 | 1,534 ms |

The 96-client cases used a 128-thread Jetty pool; the other cases used the
default 64-thread pool. Virtual-thread admission limits were 128 and 64 active
requests respectively. These results show no consistent throughput benefit, so
virtual-thread dispatch remains disabled by default.

This is not a production-representative benchmark: the dataset was small and
cached, the trials were short, and the load generator shared the server's
machine. Results do not cover cold-disk reads, updates, or remote services and
should not be generalized to other workloads.

#### Experimental embedded journal executor ####

Applications embedding a local database use virtual threads for the journal's
shared executor by default. This can also be set explicitly before creating
the journal or `BigdataSail`:

```java
properties.setProperty(Journal.Options.VIRTUAL_EXECUTOR, "true");
```

The property name is `com.bigdata.journal.Journal.virtualExecutor`. It defaults
to `true`; set it to `false` to restore platform threads. This
option is separate from the server's Jetty request-dispatch setting. It affects
shared journal work, including internal query tasks, not just queries or the
application's calling threads. Other executors and existing read and transaction
limits are unchanged.

This compatibility-oriented prototype retains the existing cached thread pool
and reuses its virtual workers; it is not a virtual-thread-per-task executor.
Like the original pool, it has no practical maximum worker count. Virtual
threads do not remove CPU, memory, or database concurrency constraints, and
per-thread resources can still be retained. Benchmark and monitor the actual
workload; use the rollback setting if appropriate.

The libraries target Java 21 bytecode and can be used by Java 21 clients.
On JDK 25, virtual threads automatically benefit from the JVM's improved
handling of synchronized monitors; native operations and other situations can
still pin a carrier thread. Query execution also avoids generating a redundant
secure UUID when the query already has an ID, on both Java 21 and JDK 25.
Benchmark results follow.

##### Embedded executor benchmark #####

On 1 December 2026, an in-process benchmark on the Windows 11 machine and JDK
described above compared sequential platform and virtual executor runs. It
loaded 12,000 triples into a transient store and used platform-thread callers
for a bound lookup, a 100-row join, and `COUNT(*)`. Each case had two trials,
each with a two-second warmup and a five-second measurement. Results were
checked, and an executor probe confirmed the selected thread type.

The table gives the median completed queries per second and the median of the
per-trial p95 latencies. Throughput includes time to finish in-flight queries.

| Workload | Concurrent callers | Platform queries/s | Platform p95 | Virtual queries/s | Virtual p95 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Lookup | 1 | 59.7 | 18.7 ms | 86.5 | 14.2 ms |
| Lookup | 4 | 299.5 | 20.7 ms | 463.3 | 12.4 ms |
| Lookup | 16 | 1,215.6 | 24.6 ms | 8,604.5 | 11.4 ms |
| Join | 1 | 44.1 | 48.2 ms | 74.9 | 16.5 ms |
| Join | 4 | 235.8 | 25.6 ms | 760.4 | 13.4 ms |
| Join | 16 | 840.6 | 34.7 ms | 2,506.6 | 14.9 ms |
| Count | 1 | 75.3 | 16.8 ms | 102.5 | 12.8 ms |
| Count | 4 | 255.1 | 42.2 ms | 377.1 | 12.4 ms |
| Count | 16 | 1,577.8 | 12.4 ms | 4,081.1 | 12.0 ms |

These short, synthetic runs suggest potential for this workload, but do not
establish a general speedup or its cause. The host was shared, the platform run
always preceded the virtual run, and results varied substantially between
repetitions. CPU, memory, worker counts, cold-disk reads, updates and remote
services were not measured.

##### Embedded executor comparison on JDK 25 #####

The same benchmark was repeated on 1 December 2026 using Oracle JDK 25.0.1.
The thread-type probes and result checks passed. The table uses the same
two-trial medians and units as the JDK 27 comparison above.

| Workload | Concurrent callers | Platform queries/s | Platform p95 | Virtual queries/s | Virtual p95 |
| --- | ---: | ---: | ---: | ---: | ---: |
| Lookup | 1 | 80.9 | 13.6 ms | 83.6 | 13.5 ms |
| Lookup | 4 | 373.8 | 12.5 ms | 402.8 | 12.5 ms |
| Lookup | 16 | 1,634.0 | 12.3 ms | 12,937.1 | 10.7 ms |
| Join | 1 | 75.3 | 14.3 ms | 110.3 | 14.1 ms |
| Join | 4 | 336.5 | 13.9 ms | 704.6 | 13.3 ms |
| Join | 16 | 1,429.3 | 13.8 ms | 1,320.8 | 13.8 ms |
| Count | 1 | 87.3 | 12.9 ms | 102.8 | 12.8 ms |
| Count | 4 | 377.4 | 12.5 ms | 402.8 | 12.5 ms |
| Count | 16 | 1,673.6 | 12.3 ms | 11,656.8 | 11.0 ms |

One 16-caller virtual join trial took approximately 63.7 seconds in total,
including the five-second measurement window; the other took approximately 5.0
seconds. Their throughputs were 198.7 and 2,442.9 queries/s respectively.
The cause of the delay was not established, and the p95 query latency does not
capture time spent finishing the trial outside measured queries. This outlier,
the small sample and the shared host make these results unsuitable for a
general performance conclusion.

##### Embedded comparison across JDK versions #####

On 1 December 2026, the same embedded benchmark was run on Oracle JDK 21.0.9,
25.0.1 and 27.0.1.1. Each JVM used the same Java 21-targeted benchmark code,
compiled core classes and existing standalone shaded JAR for dependencies.
Runs were sequential: platform then virtual on JDK 21, followed by JDK 25 and
JDK 27. Thread-type probes and query result checks passed in every run.

Each cell reports median completed queries per second and, after the slash,
the median per-trial p95 query latency in milliseconds. There were two trials
per cell, with two seconds of warmup and a five-second measurement window;
throughput includes time to finish in-flight work.

| Workload | Callers | JDK 21 platform | JDK 21 virtual | JDK 25 platform | JDK 25 virtual | JDK 27 platform | JDK 27 virtual |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| Lookup | 1 | 68.8 / 16.1 | 96.2 / 23.6 | 77.5 / 14.7 | 88.2 / 13.7 | 78.2 / 13.8 | 94.8 / 13.9 |
| Lookup | 4 | 278.0 / 16.1 | 758.3 / 18.7 | 376.4 / 13.0 | 396.3 / 12.5 | 362.1 / 12.7 | 437.1 / 13.0 |
| Lookup | 16 | 1,343.4 / 16.4 | 3,480.3 / 20.1 | 1,625.4 / 12.6 | 9,123.0 / 11.3 | 1,527.8 / 12.6 | 5,280.0 / 12.2 |
| Join | 1 | 60.9 / 23.7 | 106.4 / 27.6 | 74.0 / 15.3 | 112.1 / 14.1 | 75.2 / 14.3 | 82.0 / 16.1 |
| Join | 4 | 265.1 / 29.4 | 351.0 / 29.2 | 368.4 / 14.5 | 671.6 / 13.3 | 331.2 / 13.8 | 439.0 / 15.4 |
| Join | 16 | 550.0 / 52.1 | 701.6 / 57.3 | 1,068.7 / 20.7 | 2,270.6 / 13.8 | 943.7 / 23.3 | 1,113.3 / 26.3 |
| Count | 1 | 73.9 / 16.1 | 126.5 / 16.0 | 106.5 / 12.8 | 98.4 / 13.0 | 87.3 / 12.9 | 95.8 / 12.8 |
| Count | 4 | 279.7 / 16.2 | 468.0 / 16.0 | 432.9 / 12.4 | 414.2 / 12.5 | 372.3 / 12.5 | 404.6 / 12.7 |
| Count | 16 | 1,316.2 / 20.0 | 5,027.4 / 17.8 | 1,631.0 / 12.4 | 5,939.5 / 12.0 | 1,559.3 / 12.4 | 6,070.1 / 11.9 |

These are synthetic, warm in-memory results on a shared Windows host, not a
controlled ranking of JDKs. Run order was fixed, trials were short, and
results varied across repetitions, including the previous JDK 25 run above.
They do not measure memory, CPU, cold-disk reads, updates or remote services.

The Maven build also compiles the Angular 22 and Angular Material 3 Workbench
included in the WAR. The previous jQuery Workbench remains available at
`/legacy.html`.

#### Publishing the executable JAR ####

The manually triggered **Publish executable to Maven Central** GitHub Actions
workflow builds and publishes `uk.co.srfsoftware.blazegraph3:blazegraph-jar:3.0.2`.
It publishes only the standalone shaded JAR, not the other Maven modules. The
published sources and Javadoc cover the executable module.

Before running it, verify the namespace in Sonatype Central Portal, register the
public GPG key with a public keyserver, and configure the `maven-central` GitHub
Actions environment with secrets `CENTRAL_USERNAME` and `CENTRAL_PASSWORD`
(the Central Portal user token), `MAVEN_GPG_PRIVATE_KEY` (ASCII-armored private
key), and `MAVEN_GPG_PASSPHRASE`. Protect the environment with reviewers as
appropriate: running the workflow publishes an immutable release. The workflow
uses the selected ref and temporarily sets the reactor version to `3.0.2`;
it does not commit or tag that ref. Change the version in the workflow and
`.github/central-publishing/pom.xml` together for a subsequent release.

See the [Maven getting started guide](https://maven.apache.org/guides/getting-started/index.html)
for general Maven usage and the [parent POM](pom.xml) for this project's build
configuration.

### Samples and Examples ###
The original project's [samples](https://github.com/blazegraph/blazegraph-samples)
may be useful as historical examples; their compatibility with Blazegraph 3
has not been verified.

### Javadocs ###
The original project's [Blazegraph 2.1.5 API documentation](https://blazegraph.com/database/apidocs/index.html)
is available for historical reference; it does not document Blazegraph 3.

### Maven artifacts ###
Blazegraph 3 uses the `uk.co.srfsoftware.blazegraph3` Maven group. The current version is
`3.0.2-SNAPSHOT`; build and install it locally before using these coordinates.
The older `com.blazegraph` artifacts on Maven Central are separate releases.
To include the core platform and its dependencies:

```
    <dependency>
        <groupId>uk.co.srfsoftware.blazegraph3</groupId>
        <artifactId>bigdata-core</artifactId>
        <version>3.0.2-SNAPSHOT</version>
    </dependency>
    <!-- Use if Tinkerpop 2.5 support is needed ; See also Tinkerpop3 below. -->
    <dependency>
        <groupId>uk.co.srfsoftware.blazegraph3</groupId>
        <artifactId>bigdata-blueprints</artifactId>
        <version>3.0.2-SNAPSHOT</version>
    </dependency>
```

If you'd just link the Blazegraph Database dependencies without any of the external libraries, use the bigdata-runtime artifact.

```
    <dependency>
        <groupId>uk.co.srfsoftware.blazegraph3</groupId>
        <artifactId>bigdata-runtime</artifactId>
        <version>3.0.2-SNAPSHOT</version>
    </dependency>
```

### Deployers ###

Starting with 2.0.0, the default context path for deployment is `http://localhost:9999/blazegraph/`.  There are also Maven artifacts for WAR deployers (`blazegraph-war`), executable Jar files (`blazegraph-jar`), [Debian Package](blazegraph-deb/) (`blazegraph-deb`), [RPM](blazegraph-rpm/) (`blazegraph-rpm`), and a [Tarball](blazegraph-tgz/) (`blazegraph-tgz`).

The `bigdata-war` and `bigdata-jar` artifacts are included for legacy purposes and use the `/bigdata/` context path.

### Tinkerpop3 ###
The legacy Tinkerpop3 integration is in a separate repository. See
[Tinkerpop3](https://github.com/blazegraph/tinkerpop3). Its existing Maven
Central artifact retains its original coordinates; it is not part of this
Blazegraph 3 build.

```
    <dependency>
        <groupId>com.blazegraph</groupId>
        <artifactId>blazegraph-gremlin</artifactId>
        <version>1.0.0</version>
    </dependency>
    
```

### Triple Pattern Fragment (TPF) Server ###
The third-party [Blazegraph TPF server](https://github.com/hartig/BlazegraphBasedTPFServer)
supports Linked Data Fragments. Its compatibility with Blazegraph 3 has not
been verified.

### Blazegraph Python Client ###
The original [Blazegraph Python client](https://github.com/blazegraph/blazegraph-python)
is a separate project; its compatibility with Blazegraph 3 has not been verified.

### Blazegraph Dot Net RDF Client ###
The original [Blazegraph .NET RDF client](https://github.com/blazegraph/blazegraph-dotnetrdf)
is a separate project; its compatibility with Blazegraph 3 has not been verified.
