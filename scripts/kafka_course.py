#!/usr/bin/env python3
"""Full syllabus-style Apache Kafka curriculum -- see java_course.py for the pattern this mirrors."""

SUBJECT = "KAFKA"

MODULES = [
    ("Kafka Basics & Setup", [
        "What is Apache Kafka? An introduction to event streaming",
        "Kafka architecture: brokers, clusters, and ZooKeeper vs KRaft",
        "Installing and running Kafka locally",
        "Kafka command-line tools overview",
        "Creating your first Kafka topic",
        "Understanding Kafka's publish-subscribe model",
    ]),
    ("Topics & Partitions", [
        "Topics in Kafka explained",
        "Partitions in Kafka and why they matter",
        "Partition keys and message ordering in Kafka",
        "Replication in Kafka: the replication factor explained",
        "Leader and follower partitions in Kafka",
        "Topic configuration in Kafka: retention and cleanup policies",
    ]),
    ("Producers", [
        "Introduction to Kafka producers",
        "Writing a simple Kafka producer",
        "Producer acknowledgments (acks) in Kafka",
        "Message keys and the partitioning strategy in Kafka producers",
        "Batching and compression in Kafka producers",
        "Idempotent producers in Kafka",
        "Producer error handling and retries in Kafka",
    ]),
    ("Consumers", [
        "Introduction to Kafka consumers",
        "Writing a simple Kafka consumer",
        "Consumer groups in Kafka explained",
        "Partition assignment strategies in Kafka",
        "Offsets in Kafka: committed offset vs current offset",
        "Manual vs automatic offset commits in Kafka",
        "Consumer rebalancing in Kafka",
        "Handling consumer lag in Kafka",
    ]),
    ("Kafka Connect", [
        "Introduction to Kafka Connect",
        "Source connectors in Kafka Connect",
        "Sink connectors in Kafka Connect",
        "Configuring a Kafka Connect pipeline",
        "Common Kafka Connect use cases",
    ]),
    ("Kafka Streams", [
        "Introduction to Kafka Streams",
        "The KStream and KTable abstractions in Kafka",
        "Stateless operations in Kafka Streams: map and filter",
        "Stateful operations in Kafka Streams: aggregations",
        "Windowing in Kafka Streams",
        "Joins in Kafka Streams",
    ]),
    ("Schema Management", [
        "Why schemas matter in Kafka",
        "Introduction to the Confluent Schema Registry",
        "Avro serialization in Kafka",
        "Schema evolution and compatibility in Kafka",
        "JSON Schema and Protobuf as alternatives in Kafka",
    ]),
    ("Reliability & Delivery Guarantees", [
        "At-most-once, at-least-once, and exactly-once semantics in Kafka",
        "Kafka transactions explained",
        "Idempotency in Kafka message processing",
        "Handling duplicate messages in Kafka consumers",
        "Dead letter queues in Kafka",
        "Designing for fault tolerance in Kafka",
    ]),
    ("Performance & Scaling", [
        "Kafka throughput and latency tuning",
        "Choosing the right number of partitions in Kafka",
        "Kafka broker configuration for performance",
        "Monitoring Kafka with JMX metrics",
        "Scaling Kafka clusters horizontally",
        "Common Kafka performance pitfalls",
    ]),
    ("Security", [
        "Kafka security overview",
        "Authentication in Kafka: SASL explained",
        "Authorization and ACLs in Kafka",
        "Encrypting data in transit with Kafka (SSL/TLS)",
        "Kafka security best practices",
    ]),
    ("Kafka in Production", [
        "Kafka cluster sizing and capacity planning",
        "Kafka monitoring and alerting best practices",
        "Kafka disaster recovery and multi-datacenter replication",
        "Rolling upgrades in Kafka clusters",
        "Common Kafka production issues and troubleshooting",
        "Kafka vs other messaging systems: RabbitMQ and Pulsar",
    ]),
    ("Kafka with Spring Boot", [
        "Integrating Kafka with Spring Boot",
        "Configuring a Kafka producer in Spring Boot",
        "Configuring a Kafka consumer in Spring Boot",
        "Spring Kafka error handling and retry",
        "Testing Kafka integrations in Spring Boot",
        "Kafka listener containers in Spring Boot",
    ]),
    ("Real-World Kafka Patterns", [
        "Event sourcing with Kafka",
        "The outbox pattern with Kafka",
        "Change data capture (CDC) with Kafka",
        "Building a microservices event bus with Kafka",
        "Kafka for log aggregation",
        "Kafka interview questions and concepts recap",
    ]),
    ("Kafka Internals", [
        "How Kafka stores data on disk: log segments explained",
        "The commit log abstraction in Kafka",
        "Zero-copy and Kafka's performance secrets",
        "Controller election in Kafka",
        "In-sync replicas (ISR) in Kafka explained",
        "Kafka's design philosophy and trade-offs",
    ]),
    ("Kafka Ecosystem Tools", [
        "Kafka Manager and Kafka UI tools",
        "Using kafkacat/kcat for debugging Kafka",
        "ksqlDB for stream processing in Kafka",
        "MirrorMaker for cross-cluster replication",
        "The Confluent Platform overview",
        "The Kafka REST Proxy explained",
    ]),
    ("Advanced Consumer Patterns", [
        "Consumer pause and resume in Kafka",
        "Seeking to a specific offset in Kafka",
        "Multi-threaded consumer patterns in Kafka",
        "Static group membership in Kafka",
        "Cooperative rebalancing in Kafka",
        "Exactly-once consumer patterns in Kafka",
    ]),
    ("Kafka Design & Architecture Patterns", [
        "Designing topic naming conventions in Kafka",
        "Choosing between many small topics vs few large topics",
        "Multi-tenancy in Kafka",
        "Kafka as a system of record vs a message queue",
        "Common Kafka anti-patterns to avoid",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"kafka-{seq:03d}-{base}"


def build_plan():
    plan = []
    seq = 1
    for module_name, topics in MODULES:
        for topic in topics:
            plan.append({
                "subject": SUBJECT,
                "track": "FUNDAMENTALS",
                "grade": "ALL",
                "seq": seq,
                "slug": slugify(topic, seq),
                "topic": f"{topic} (module: {module_name})",
                "module": module_name,
            })
            seq += 1
    return plan


if __name__ == "__main__":
    plan = build_plan()
    print(f"{len(plan)} lessons across {len(MODULES)} modules")
