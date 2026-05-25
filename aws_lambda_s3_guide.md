# AWS Lambda & S3 Upload with Java — Complete Conceptual Guide

This guide explains how to upload files/data to Amazon S3 using an AWS Lambda function written in Java (using AWS SDK v2 and Maven). It is designed to work completely within the AWS Free Tier.

---

## 1. High-Level Architecture

```mermaid
flowchart LR
    A["You / Client"] -->|"Invoke (JSON Payload)"| B["AWS Lambda Function<br/>(Java 11 Corretto)"]
    B -->|"Uploads Object via SDK"| C["Amazon S3 Bucket"]
    C -->|"Returns Upload Confirmation"| B
    B -->|"Generates Pre-signed URL"| A
    B -->|"Logs Execution"| D["CloudWatch Logs"]
```

1. **Trigger:** You send a JSON payload (containing text content, JSON data, or a request for a CSV) to the Lambda function.
2. **Execution:** AWS Lambda instantiates your Java class and executes the `handleRequest` method.
3. **Storage:** The function uses the AWS SDK v2 S3 Client to stream the content directly into your designated S3 bucket.
4. **Presigned Link:** The function dynamically requests a temporary, secure, pre-signed download link from S3 and returns it to you in the JSON response.

---

## 2. Core Concepts

### 2.1 Amazon S3 (Simple Storage Service)
S3 is a highly reliable object storage service. 
* **Buckets:** The top-level containers for data. Bucket names must be **globally unique** across all AWS accounts.
* **Objects:** The files stored. Every object consists of a **Key** (the unique path/filename like `reports/daily.csv`) and the **Body** (the actual bytes/data).
* **MIME Types (Content-Type):** S3 uses this metadata to decide how browsers should handle the file (e.g., displaying `application/json` or downloading a `text/csv`).

### 2.2 AWS Lambda (Serverless Compute)
Lambda executes code on-demand without managing active virtual servers.
* **RequestHandler:** In Java, your class implements `RequestHandler<Map<String, Object>, Map<String, Object>>` to receive the incoming JSON input (as a Map) and return a JSON response.
* **Cold Starts vs. Warm Starts:** 
  * **Cold Start:** When a Lambda function hasn't been invoked recently, AWS spins up a new JVM container. For Java, this can take 3 to 5 seconds.
  * **Warm Start:** If invoked again quickly, AWS reuses the container. This takes milliseconds. 
  * **Optimisation:** We initialize our `S3Client` and `S3Presigner` as `static final` variables outside the handler method, so they are only initialized once during the cold start and reused during warm starts.

### 2.3 IAM Roles & Policies
By default, Lambda functions have no access to other AWS services. We associate our Lambda function with an **IAM Execution Role** containing a policy that explicitly allows access to our S3 bucket.

```json
{
    "Version": "2012-10-17",
    "Statement": [
        {
            "Sid": "AllowS3Upload",
            "Effect": "Allow",
            "Action": [
                "s3:PutObject",
                "s3:GetObject"
            ],
            "Resource": "arn:aws:s3:::YOUR-BUCKET-NAME/*"
        }
    ]
}
```

---

## 3. How to Deploy the Java Lambda

### Step 1: Create your S3 Bucket
1. Go to the **S3 Console** in AWS.
2. Click **Create bucket**.
3. Name it uniquely (e.g., `divya-lambda-s3-demo`) and choose your region (e.g., `ap-south-1`).
4. Keep **Block all public access** checked (we will secure access via pre-signed URLs).
5. Click **Create bucket**.

### Step 2: Build the Deployment Package (Fat JAR)
Because AWS Lambda does not install external Java dependencies dynamically, we bundle everything (our handler + AWS S3 SDK + Gson) into a single "fat JAR" using the **Maven Shade Plugin** configured in your `pom.xml`.

Run this command in your project root:
```bash
mvn clean package
```
This will compile your Java classes and package them into:
`target/demo2-1.0-SNAPSHOT.jar`

### Step 3: Create the IAM Role for Lambda
1. Open the **IAM Console** -> **Roles** -> **Create role**.
2. Select **AWS service** and choose **Lambda** as the use case.
3. Attach the following policies:
   * `AWSLambdaBasicExecutionRole` (for writing log outputs to CloudWatch)
   * `AmazonS3FullAccess` (or a custom scoped policy matching your bucket)
4. Name the role (e.g., `LambdaS3UploadRole`) and save.

### Step 4: Deploy to AWS Lambda
1. Go to the **Lambda Console** -> **Create function**.
2. Select **Author from scratch**.
   * **Function Name:** `s3-file-uploader`
   * **Runtime:** **Java 11 (Corretto)** or **Java 17 (Corretto)**
   * **Execution role:** Choose the role you created in Step 3 (`LambdaS3UploadRole`).
3. Click **Create function**.
4. In the **Code** tab, click **Upload from** -> **.zip or .jar file**.
5. Upload your fat JAR (`target/demo2-1.0-SNAPSHOT.jar`).
6. Scroll down to **Runtime settings** -> click **Edit**.
   * Change the **Handler** text to: `org.example.S3FileUploadHandler::handleRequest`
   * Click **Save**.

### Step 5: Configure Environment Variables
1. Navigate to the **Configuration** tab -> **Environment variables** -> **Edit** -> **Add environment variable**.
   * **Key:** `S3_BUCKET_NAME`
   * **Value:** Your exact S3 Bucket Name (e.g. `divya-lambda-s3-demo`).
2. Click **Save**.
3. *Recommendation:* Under **Configuration** -> **General configuration**, increase the **Timeout** from `3 sec` to `15 sec` to easily handle JVM cold starts.

---

## 4. How to Test Your Lambda Function

Create a **Test Event** in the Lambda Console using one of these payloads:

### Test Case A: Upload Plain Text
```json
{
  "action": "upload_text",
  "content": "Hello World! This is plain text uploaded via Java Lambda. 🚀",
  "filename": "text-files/hello-java.txt"
}
```

### Test Case B: Upload JSON Document
```json
{
  "action": "upload_json",
  "content": "{\"username\":\"divya\",\"project\":\"LambdaJava\"}",
  "filename": "json-files/metadata.json"
}
```

### Test Case C: Auto-generate and Upload a CSV Report
```json
{
  "action": "upload_generated_file"
}
```

Each execution will return a JSON payload with a secure `download_url`. You can paste that URL directly into your browser to download your newly uploaded S3 object!

---

## 5. Troubleshooting & Tips

* **`ClassNotFoundException`:** Ensure your Handler string matches exactly: `org.example.S3FileUploadHandler::handleRequest`.
* **Access Denied:** Verify your IAM Role has both `s3:PutObject` and `s3:GetObject` permissions for your target bucket.
* **Timeout issues:** The first call can be slow (JVM cold start). Make sure the timeout is increased to at least 15 seconds.
