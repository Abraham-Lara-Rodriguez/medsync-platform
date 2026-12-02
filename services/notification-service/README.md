# Notification Service

Notification Service consumes appointment events from the `notification-service-group`
Kafka topic with the `notification-service` consumer group. It sends an English
confirmation email over SMTP when an appointment is created. See the
[appointment notification backlog](../appointment-service/README.md#email-notifications)
for the other appointment events.

## Configuration

The worker requires Spring Cloud Config Server at startup. Set
`CONFIG_SERVER_HOSTNAME`, `CONFIG_SERVER_PORT`, `SERVER_USER`, and
`SERVER_PASSWORD` as for the other services. Select a profile with
`NOTIFICATION_SERVER_PROFILES`.

| Profile | Kafka broker | SMTP server |
| --- | --- | --- |
| `dev` (default when started directly) | `localhost:9092` | `localhost:1025` |
| `prod` (default in this Compose stack) | `kafka:29092` | `mailpit:1025` |

The Compose profile uses Mailpit for testing. When deploying with a real SMTP
provider, configure the provider's host, port, credentials, TLS, and sender.
Use `MEDSYNC_MAIL_FROM` to override the default sender.

## Run with Docker Compose

From the repository root:

```sh
docker compose --env-file deployment/env/.env.docker -f deployment/docker-compose.yml up -d --build --wait config-service notification-service
```

The worker has no HTTP endpoint. With the full stack running, create a test
appointment through the gateway and inspect [Mailpit](http://localhost:8025)
to verify delivery.
