#!/usr/bin/env python3
"""Full syllabus-style AWS curriculum -- see java_course.py for the pattern this mirrors."""

SUBJECT = "AWS"

MODULES = [
    ("AWS Fundamentals", [
        "What is cloud computing? An introduction to AWS",
        "AWS global infrastructure: regions and availability zones",
        "Creating and securing your AWS account",
        "The AWS Management Console overview",
        "Introduction to the AWS CLI",
        "Understanding AWS pricing and the free tier",
    ]),
    ("IAM", [
        "Introduction to AWS IAM",
        "IAM users, groups, and roles explained",
        "IAM policies: understanding the JSON structure",
        "Creating a least-privilege IAM policy",
        "IAM roles for EC2 and other AWS services",
        "Multi-factor authentication (MFA) in AWS",
        "AWS IAM best practices",
    ]),
    ("EC2", [
        "Introduction to Amazon EC2",
        "Launching your first EC2 instance",
        "EC2 instance types explained",
        "Security groups in EC2",
        "EC2 key pairs and SSH access",
        "EBS volumes and EC2 storage",
        "Elastic IPs in EC2",
        "Auto Scaling groups in EC2",
    ]),
    ("S3", [
        "Introduction to Amazon S3",
        "Creating and configuring an S3 bucket",
        "S3 storage classes explained",
        "S3 bucket policies and permissions",
        "S3 versioning and lifecycle rules",
        "Presigned URLs in S3",
        "S3 static website hosting",
        "S3 best practices for cost and performance",
    ]),
    ("VPC & Networking", [
        "Introduction to Amazon VPC",
        "Subnets, route tables, and internet gateways in a VPC",
        "Public vs private subnets in AWS",
        "NAT gateways in AWS",
        "Security groups vs network ACLs in AWS",
        "VPC peering explained",
        "Elastic Load Balancing in AWS",
        "Route 53 and DNS in AWS",
    ]),
    ("RDS & Databases", [
        "Introduction to Amazon RDS",
        "Launching an RDS database instance",
        "RDS Multi-AZ deployments explained",
        "RDS read replicas",
        "Introduction to Amazon DynamoDB",
        "Choosing between RDS and DynamoDB",
    ]),
    ("Lambda & Serverless", [
        "Introduction to AWS Lambda",
        "Writing your first Lambda function",
        "Lambda triggers and event sources",
        "Lambda environment variables and configuration",
        "Lambda cold starts explained",
        "Building a serverless API with Lambda and API Gateway",
        "AWS Step Functions for serverless orchestration",
    ]),
    ("API Gateway", [
        "Introduction to Amazon API Gateway",
        "Creating a REST API with API Gateway",
        "API Gateway authorizers and security",
        "API Gateway stages and deployment",
    ]),
    ("Messaging & Integration", [
        "Introduction to Amazon SQS",
        "SQS standard queues vs FIFO queues",
        "Introduction to Amazon SNS",
        "SNS and SQS working together: the fan-out pattern",
        "Introduction to Amazon EventBridge",
        "Choosing between SQS, SNS, and EventBridge",
    ]),
    ("Monitoring & Management", [
        "Introduction to Amazon CloudWatch",
        "CloudWatch metrics and alarms",
        "CloudWatch Logs explained",
        "AWS CloudTrail for auditing",
        "AWS Config for compliance",
        "AWS Systems Manager basics",
    ]),
    ("Containers", [
        "Introduction to containers on AWS",
        "Amazon ECS explained",
        "Amazon EKS explained",
        "AWS Fargate: serverless containers",
        "Amazon ECR: Elastic Container Registry",
        "Choosing between ECS, EKS, and Fargate",
    ]),
    ("Infrastructure as Code", [
        "Introduction to AWS CloudFormation",
        "Writing your first CloudFormation template",
        "Introduction to the AWS CDK",
        "Terraform with AWS basics",
        "Infrastructure as code best practices",
    ]),
    ("Security & Compliance", [
        "The AWS shared responsibility model explained",
        "AWS KMS: the key management service",
        "AWS Secrets Manager",
        "AWS WAF: the web application firewall",
        "AWS Shield and DDoS protection",
        "AWS security best practices checklist",
    ]),
    ("Cost Management", [
        "Understanding your AWS bill",
        "AWS Cost Explorer basics",
        "AWS Budgets and alerts",
        "Reserved Instances and Savings Plans explained",
        "Cost optimization strategies on AWS",
    ]),
    ("High Availability & Disaster Recovery", [
        "Designing for high availability on AWS",
        "Multi-region architecture on AWS",
        "Backup strategies on AWS",
        "Disaster recovery strategies on AWS",
        "The AWS Well-Architected Framework overview",
    ]),
    ("DevOps on AWS", [
        "Introduction to AWS CodePipeline",
        "AWS CodeBuild explained",
        "AWS CodeDeploy explained",
        "CI/CD pipelines on AWS",
        "AWS CodeCommit basics",
        "Blue/green deployments on AWS",
    ]),
    ("AWS Certification & Career", [
        "Choosing the right AWS certification path",
        "AWS Cloud Practitioner exam overview",
        "Common AWS interview questions and concepts recap",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"aws-{seq:03d}-{base}"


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
