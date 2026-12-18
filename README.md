# Client Issue Tracker

A Spring Boot web application for tracking client projects, change requests, incidents and CVE remediation tasks. The home page links to client and project management, the work queue and the CVE report.

## Run locally

Install a **JDK 21** and set `JAVA_HOME` to the JDK directory. Check `java -version` in a new terminal. The Maven wrapper downloads Maven and dependencies on the first run.

From the directory containing `pom.xml`, run the following in Windows PowerShell.

```powershell
.\mvnw.cmd spring-boot:run
```

On macOS or Linux, use `sh mvnw spring-boot:run`.

Open [the home page](http://localhost:8080/). The home page shows which database is in use. Stop the application with Ctrl+C. To use a different port, set the `SERVER_PORT` environment variable before starting it.

### Keep work between restarts

The command above opens a temporary demo with sample data. **Stopping the demo discards your changes.** To keep your own records, use the `local` profile every time you start the app. In PowerShell, run the following from the project directory.

```powershell
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local"
```

On macOS or Linux, use `sh mvnw spring-boot:run -Dspring-boot.run.profiles=local`.

Check for **Local database** at [127.0.0.1:8080](http://127.0.0.1:8080/). The first launch starts empty. Add a client, a project and an issue. Change its status, stop the app with Ctrl+C and run the same command again. The issue and its history should still appear.

Local mode stores data in `data/issuetracker.mv.db` under the project directory. Git ignores this directory. Stop the app before copying the file for a backup. Running the demo again leaves this file alone. Switching profiles does not transfer records between databases.

## Quick demo

Start in **Demo database** mode with the sample records. You can reset the demo by restarting the app.

1. In **Projects**, open **Public website**. Filter by **Change request**, **Open** and **Anna**, then select **Apply**. Open **Update opening hours** and move it to **In development**.
2. Select **Back to work queue**. All four filters are still selected. The list is empty because the request has left the **Open** status. Select **Reset** to see it again.
3. Open **Sign-in interrupted**. Choose **Resolved**, enter the incident start time as the restoration time and add a resolution note. Return it to **Investigating** with a reason. The details now say **Awaiting restoration**, and the earlier resolution remains in the history.
4. Open **CVE report**. Select the CVE ID in the **Image viewer** row and change the affected version to `2.3.4` using **Edit issue**. Save and select **Back to CVE report**. Download the CSV and compare the version and row order. The component `Reports, CSV` should occupy one cell.

## Try the workflows

1. Open **Clients** and add a client. Open **Projects** to create a project for that client. Names are trimmed and compared without regard to case. Two clients can each have a project with the same name.
2. Select **New issue**. Only active projects accept new issues. You can rename, deactivate and reactivate projects without losing existing work.
3. Filter the **Work queue** by project, type, status or assignee. Use **Back to work queue** on an issue to restore the filters or select **Work queue** in the top navigation to start fresh. The default view shows open work ordered by latest update. Select Completed or Resolved to find closed items.
4. Open an issue to edit its title, description, priority, assignee or deadline. For incidents, you can also correct the start time and impact. For CVE tasks, you can update the affected version and add, change or remove the advisory link. The project, type, CVE ID and component stay fixed. Change status separately to record a timestamped history entry.
5. Open **CVE report** to view outstanding tasks by deadline or download the same rows as a UTF-8 CSV. Overdue tasks are highlighted. Undated tasks come last.

### Status rules

- **Change requests** move from Open through In development and In testing. Return failed tests to development or add a testing note to complete the request. Reopening requires a reason.
- **Incidents** require a start time and impact summary. Investigate before resolving. Record a resolution note and a restoration time at or after the incident start. Reopening requires a reason and keeps the previous restoration in history.
- **CVE tasks** require a CVE ID, component and affected version. Each project can register a given CVE once per component. Assessment requires an assignee and deadline. Move assessed work to In progress, then record the solution and test results to complete it. Reopening returns it to Assessed.

## Development setup

The application uses Java 21, Spring Boot 4.2, Spring MVC, Thymeleaf, Bootstrap 5 (served locally through WebJars), Jakarta Bean Validation, Spring Data JPA, Hibernate and H2. Maven builds the server and serves the UI without a separate frontend build.

In demo mode Hibernate creates an in-memory H2 schema on startup and `src/main/resources/data.sql` loads two clients, three projects and four issues. The `local` profile uses a file, skips the sample script and binds the server to the loopback address. Both modes use the sample team members Anna and Mark. The application has no sign-in or production access control. Use it for local development with sample data only.

The [H2 console](http://localhost:8080/h2-console) is enabled in demo mode only. Use JDBC URL `jdbc:h2:mem:issuetracker`, user `sa` and an empty password. The tables are `clients`, `projects`, `issues` and `status_history`. Settings live in `src/main/resources/application.properties` and `application-local.properties`.

## Tests

Run `.\mvnw.cmd test` in PowerShell or `sh mvnw test` on macOS and Linux. JUnit tests cover service rules, MVC validation, project activation, edit protection, database constraints, rollback, all three issue workflows and CSV output. The restart test opens the same temporary H2 file twice. Other integration tests use an in-memory database.

### Manual checks with the demo data

Start a fresh demo for the following checks. Restart the demo to reset it between runs.

| What to try | Expected result |
| --- | --- |
| Add a client named `Acme`, then try ` acme `. | Only one client is saved. The second submission shows a name error. |
| Deactivate Client portal and open New issue. | The project disappears from the picker. Its existing issues remain accessible. Reactivating the project brings it back. |
| Open Update opening hours, move it through development and testing, and complete it with a testing note. | The default queue hides the request. Filtering by Completed finds it. Reopening requires a reason. |
| Resolve Sign-in interrupted with a restoration time after the incident started and a note. Reopen it with a reason. | The current restoration clears. The previous restoration time and both notes remain in the history. |
| Edit the reopened incident. Try a start time one second after the earlier restoration, then correct it and save. | The form flags the later time and keeps your draft. Correcting the start and impact leaves the history intact. |
| Edit Review image component. Change the affected version and add an HTTPS advisory link. | The link opens from the issue details. The updated version appears in the report and CSV. |
| Open the CVE report and download the CSV. | The overdue task comes first. The undated task comes last. The component `Reports, CSV` occupies one field. |
| Open `/issues?status=unknown` and select Reset. | The queue identifies the invalid filter. Reset returns to the default queue. |
