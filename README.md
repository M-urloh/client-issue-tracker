# Client Issue Tracker

A Spring Boot web application for tracking client projects, change requests, incidents and CVE remediation tasks. The home page links to client and project management, the work queue and the CVE report.

## Run locally

Install a **JDK 21** and set `JAVA_HOME` to the JDK directory. Check `java -version` in a new terminal. The Maven wrapper downloads Maven and dependencies on the first run.

From the directory containing `pom.xml`, run the following in Windows PowerShell.

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, use `sh mvnw spring-boot:run`.

Open [the home page](http://localhost:8080/). Stop the application with Ctrl+C. To use a different port, set the `SERVER_PORT` environment variable before starting it.

## Try the workflows

1. Open **Clients** and add a client. Open **Projects** to create a project for that client. Names are trimmed and compared without regard to case. Two clients can each have a project with the same name.
2. Select **New issue**. Only active projects accept new issues. You can rename, deactivate and reactivate projects without losing existing work.
3. Filter the **Work queue** by project, type, status or assignee. The default view shows open work ordered by latest update. Select Completed or Resolved to find closed items.
4. Open an issue to edit its title, description, priority, assignee or deadline. The project, type, CVE ID and component stay fixed. Change status separately to record a timestamped history entry.
5. Open **CVE report** to view outstanding tasks by deadline or download the same rows as a UTF-8 CSV. Overdue tasks are highlighted. Undated tasks come last.

### Status rules

- **Change requests** move from Open through In development and In testing. Return failed tests to development or add a testing note to complete the request. Reopening requires a reason.
- **Incidents** require a start time and impact summary. Investigate before resolving. Record a resolution note and a restoration time at or after the incident start. Reopening requires a reason and keeps the previous restoration in history.
- **CVE tasks** require a CVE ID, component and affected version. Each project can register a given CVE once per component. Assessment requires an assignee and deadline. Move assessed work to In progress, then record the solution and test results to complete it. Reopening returns it to Assessed.

## Development setup

The application uses Java 21, Spring Boot 4.2, Spring MVC, Thymeleaf, Bootstrap 5 (served locally through WebJars), Jakarta Bean Validation, Spring Data JPA, Hibernate and H2. Maven builds the server and serves the UI without a separate frontend build.

The default H2 database is **in memory**. Hibernate creates the schema on startup and `src/main/resources/data.sql` loads two clients, three projects and four issues. **Restarting resets all changes.** The sample team members are Anna and Mark. There is no sign-in or production access control. Use this configuration for local development with sample data only.

For local inspection, open the [H2 console](http://localhost:8080/h2-console) while the app runs. Use JDBC URL `jdbc:h2:mem:issuetracker`, user `sa` and an empty password. The tables are `clients`, `projects`, `issues` and `status_history`. Settings live in `src/main/resources/application.properties`.

## Tests

Run `.\mvnw.cmd test` in PowerShell or `sh mvnw test` on macOS and Linux. JUnit tests cover service rules, CSV escaping, MVC validation, project activation, edit protection, database constraints, rollback and status history.
