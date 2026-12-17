-- Hibernate creates a fresh in-memory schema before this demonstration data loads.
INSERT INTO clients (name) VALUES ('Daugava'), ('Liepāja Studio');

INSERT INTO projects (client_id, name, active) VALUES
    (1, 'Client portal', TRUE),
    (2, 'Public website', TRUE),
    (1, 'Legacy portal', FALSE);

INSERT INTO issues (project_id, type, title, description, priority, assignee, deadline,
                    status, created_at, updated_at)
VALUES (2, 'CHANGE_REQUEST', 'Update opening hours', 'Show Saturday hours on the contact page.',
        'MEDIUM', 'Anna', CURRENT_DATE + 5, 'OPEN', CURRENT_TIMESTAMP - INTERVAL '2' HOUR,
        CURRENT_TIMESTAMP - INTERVAL '2' HOUR);

INSERT INTO issues (project_id, type, title, description, priority, incident_start, impact_summary,
                    status, created_at, updated_at)
VALUES (1, 'INCIDENT', 'Sign-in interrupted', 'The sign-in page returns an error.',
        'HIGH', DATE_TRUNC('MINUTE', CURRENT_TIMESTAMP) - INTERVAL '50' MINUTE, 'Clients cannot open their requests.',
        'INVESTIGATING', CURRENT_TIMESTAMP - INTERVAL '45' MINUTE, CURRENT_TIMESTAMP - INTERVAL '40' MINUTE);

-- Illustrative components and versions for the report and CSV export.
INSERT INTO issues (project_id, type, title, description, priority, assignee, deadline,
                    cve_id, component, affected_version, status, created_at, updated_at)
VALUES (1, 'CVE_TASK', 'Update export component', 'Upgrade the export library and test file downloads.',
        'HIGH', 'Mark', CURRENT_DATE - 1, 'CVE-2025-12345', 'Reports, CSV', '1.2.0',
        'ASSESSED', CURRENT_TIMESTAMP - INTERVAL '4' DAY, CURRENT_TIMESTAMP - INTERVAL '2' DAY),
       (2, 'CVE_TASK', 'Review image component', 'Check the image library used by the public website.',
        'MEDIUM', NULL, NULL, 'CVE-2025-12345', 'Image viewer', '2.1.0',
        'REGISTERED', CURRENT_TIMESTAMP - INTERVAL '1' HOUR, CURRENT_TIMESTAMP - INTERVAL '1' HOUR);

INSERT INTO status_history (issue_id, entry_index, previous_status, new_status, changed_at, note)
SELECT id, 0, NULL, CASE WHEN type = 'CHANGE_REQUEST' THEN 'OPEN' ELSE 'REGISTERED' END, created_at, NULL
FROM issues;

INSERT INTO status_history (issue_id, entry_index, previous_status, new_status, changed_at, note)
SELECT id, 1, 'REGISTERED', status, updated_at, 'Checking the sign-in service.'
FROM issues WHERE status = 'INVESTIGATING';

INSERT INTO status_history (issue_id, entry_index, previous_status, new_status, changed_at, note)
SELECT id, 1, 'REGISTERED', status, updated_at, 'Assigned for remediation.'
FROM issues WHERE status = 'ASSESSED';
