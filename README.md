# High-Concurrency Task Engine & Transaction Simulator

![Language](https://img.shields.io/badge/language-Java-blue.svg)
![Architecture](https://img.shields.io/badge/concurrency-Multi--threaded-orange.svg)
![Type](https://img.shields.io/badge/networking-Async--Fetch-brightgreen.svg)

A high-performance Java framework demonstrating advanced concurrency control, thread lifecycle management, and race-condition prevention. The repository consists of two primary multithreaded systems: a **Transactional Bank Simulator** that securely processes concurrent account mutations, and an **Asynchronous Web Fetcher** with a real-time monitor interface.

---

## Key Design Principles

* **Concurrency Control & Memory Locking:** Implements strict synchronization blocks and intrinsic locks to prevent data corruption and race conditions when multiple worker threads attempt to mutate shared memory simultaneously.
* **Graceful Thread Interruption:** Engineered with robust cancellation protocols. The launcher and worker threads continuously monitor interrupt flags (`isInterrupted()`) to allow for safe, immediate halting of operations without causing deadlocks or memory leaks.
* **Asynchronous UI Decoupling:** Strictly segregates heavy network I/O operations from the graphical interface. Uses Swing thread-safe invocation methods to update visual status tables dynamically as background HTTP requests complete.
* **Worker Delegation Pipelines:** Utilizes a centralized launcher to parse large workloads, dynamically dispatching segments to a scalable pool of worker threads based on available system resources.

---

## Technical Architecture & Core Modules

### 1. `Bank Transaction Simulator`
A multithreaded financial transaction processor designed to handle dense batch operations.
* **Thread-Safe Account Mutations:** Prevents classic concurrency issues (e.g., lost updates) by enforcing strict locking protocols over individual account objects during transfer calculations.
* **Dynamic Worker Allocation:** Parses external transaction log files and dynamically spins up processing threads (configurable via command-line arguments) to distribute the computation load evenly.

### 2. `Concurrent Web Fetcher & Monitor`
A scalable HTTP requesting engine wrapped in a real-time graphical dashboard.
* **Parallel Network I/O:** Bypasses sequential bottlenecking by launching isolated worker threads for every pending network request, maximizing bandwidth utilization.
* **Interrupt-Safe Architecture:** Handles complex timing edge-cases. If a system-wide "Stop" command is issued exactly while the launcher is initializing a new worker, internal reentrancy locks ensure the new worker is safely aborted before consuming network resources.
* **Real-Time Data Table:** As HTTP payloads are downloaded, background threads asynchronously push status updates and byte-counts back to the main UI table without freezing the application.