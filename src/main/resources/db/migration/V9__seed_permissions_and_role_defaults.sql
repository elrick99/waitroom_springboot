-- gen_random_uuid() est disponible nativement depuis PostgreSQL 13 (aucune extension requise).

INSERT INTO permissions (id, code, category, description) VALUES
    (gen_random_uuid(), 'ORGANIZATION_VIEW',   'ORGANIZATION', 'Consulter les informations de l''organisation'),
    (gen_random_uuid(), 'ORGANIZATION_MANAGE', 'ORGANIZATION', 'Modifier les informations de l''organisation'),
    (gen_random_uuid(), 'USER_VIEW',           'USER',         'Consulter les utilisateurs'),
    (gen_random_uuid(), 'USER_CREATE',         'USER',         'Créer un utilisateur'),
    (gen_random_uuid(), 'USER_UPDATE',         'USER',         'Modifier un utilisateur'),
    (gen_random_uuid(), 'USER_MANAGE_STATUS',  'USER',         'Activer/désactiver un utilisateur'),
    (gen_random_uuid(), 'USER_MANAGE_ROLE',    'USER',         'Modifier le rôle d''un utilisateur'),
    (gen_random_uuid(), 'PERMISSION_MANAGE',   'USER',         'Modifier les permissions associées aux rôles'),
    (gen_random_uuid(), 'SERVICE_VIEW',        'SERVICE',      'Consulter les services'),
    (gen_random_uuid(), 'SERVICE_MANAGE',      'SERVICE',      'Créer/modifier/désactiver un service'),
    (gen_random_uuid(), 'COUNTER_VIEW',        'COUNTER',      'Consulter les guichets'),
    (gen_random_uuid(), 'COUNTER_MANAGE',      'COUNTER',      'Créer/modifier/désactiver un guichet'),
    (gen_random_uuid(), 'COUNTER_LOGIN',       'COUNTER',      'Se connecter/déconnecter d''un guichet'),
    (gen_random_uuid(), 'QUEUE_VIEW',          'QUEUE',        'Consulter les files d''attente'),
    (gen_random_uuid(), 'QUEUE_MANAGE',        'QUEUE',        'Mettre en pause/reprendre une file'),
    (gen_random_uuid(), 'TICKET_CREATE',       'TICKET',       'Créer un ticket manuellement'),
    (gen_random_uuid(), 'TICKET_VIEW',         'TICKET',       'Consulter les tickets'),
    (gen_random_uuid(), 'TICKET_CALL',         'TICKET',       'Appeler le prochain ticket'),
    (gen_random_uuid(), 'TICKET_RECALL',       'TICKET',       'Rappeler un ticket'),
    (gen_random_uuid(), 'TICKET_START',        'TICKET',       'Démarrer le traitement d''un ticket'),
    (gen_random_uuid(), 'TICKET_COMPLETE',     'TICKET',       'Terminer un ticket'),
    (gen_random_uuid(), 'TICKET_CANCEL',       'TICKET',       'Annuler un ticket'),
    (gen_random_uuid(), 'TICKET_NO_SHOW',      'TICKET',       'Marquer un ticket absent'),
    (gen_random_uuid(), 'TICKET_TRANSFER',     'TICKET',       'Transférer un ticket vers un autre service'),
    (gen_random_uuid(), 'APPOINTMENT_VIEW',    'APPOINTMENT',  'Consulter les rendez-vous'),
    (gen_random_uuid(), 'APPOINTMENT_MANAGE',  'APPOINTMENT',  'Créer/modifier/annuler un rendez-vous'),
    (gen_random_uuid(), 'APPOINTMENT_CHECKIN', 'APPOINTMENT',  'Enregistrer l''arrivée d''un rendez-vous'),
    (gen_random_uuid(), 'DISPLAY_VIEW',        'DISPLAY',      'Consulter l''état d''un écran'),
    (gen_random_uuid(), 'DISPLAY_MANAGE',      'DISPLAY',      'Créer/configurer un écran d''affichage'),
    (gen_random_uuid(), 'STATISTICS_VIEW',     'STATISTICS',   'Consulter les statistiques'),
    (gen_random_uuid(), 'AUDIT_VIEW',          'AUDIT',        'Consulter le journal d''audit');

-- SUPER_ADMIN et ADMIN : toutes les permissions par défaut.
INSERT INTO role_permissions (id, role, permission_id, organization_id, created_at)
SELECT gen_random_uuid(), 'SUPER_ADMIN', id, NULL, now() FROM permissions;

INSERT INTO role_permissions (id, role, permission_id, organization_id, created_at)
SELECT gen_random_uuid(), 'ADMIN', id, NULL, now() FROM permissions;

-- MANAGER : gestion services/guichets/agents/RDV, consultation stats, pas de gestion d'organisation ni de rôles.
INSERT INTO role_permissions (id, role, permission_id, organization_id, created_at)
SELECT gen_random_uuid(), 'MANAGER', id, NULL, now()
FROM permissions
WHERE code IN (
    'SERVICE_VIEW', 'SERVICE_MANAGE',
    'COUNTER_VIEW', 'COUNTER_MANAGE',
    'QUEUE_VIEW', 'QUEUE_MANAGE',
    'USER_VIEW', 'USER_CREATE', 'USER_UPDATE', 'USER_MANAGE_STATUS',
    'TICKET_VIEW',
    'APPOINTMENT_VIEW', 'APPOINTMENT_MANAGE',
    'DISPLAY_VIEW', 'DISPLAY_MANAGE',
    'STATISTICS_VIEW'
);

-- AGENT : traitement des tickets sur son guichet.
INSERT INTO role_permissions (id, role, permission_id, organization_id, created_at)
SELECT gen_random_uuid(), 'AGENT', id, NULL, now()
FROM permissions
WHERE code IN (
    'TICKET_VIEW', 'TICKET_CALL', 'TICKET_RECALL', 'TICKET_START',
    'TICKET_COMPLETE', 'TICKET_CANCEL', 'TICKET_NO_SHOW', 'TICKET_TRANSFER',
    'COUNTER_LOGIN', 'QUEUE_VIEW'
);

-- RECEPTIONIST : création de tickets et gestion des arrivées de rendez-vous.
INSERT INTO role_permissions (id, role, permission_id, organization_id, created_at)
SELECT gen_random_uuid(), 'RECEPTIONIST', id, NULL, now()
FROM permissions
WHERE code IN (
    'TICKET_CREATE', 'TICKET_VIEW', 'QUEUE_VIEW',
    'APPOINTMENT_VIEW', 'APPOINTMENT_MANAGE', 'APPOINTMENT_CHECKIN'
);

-- DISPLAY : lecture seule pour l'affichage écran.
INSERT INTO role_permissions (id, role, permission_id, organization_id, created_at)
SELECT gen_random_uuid(), 'DISPLAY', id, NULL, now()
FROM permissions
WHERE code IN ('DISPLAY_VIEW', 'QUEUE_VIEW', 'TICKET_VIEW');
