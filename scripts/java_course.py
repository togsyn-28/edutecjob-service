#!/usr/bin/env python3
"""
Full syllabus-style Java curriculum -- 17 modules, ~105 lessons, each a
single granular concept (not 3 broad topics repeated). Sequenced so
sequence_no reflects a real learning order: fundamentals -> OOP ->
collections -> Java 8+ -> concurrency -> I/O -> memory -> design patterns
-> JDBC -> testing.
"""

# (title, topic prompt fed to generate_script)
MODULES = [
    ("Java Basics & Setup", [
        "What is Java? A beginner-friendly explanation of the JVM, JDK, and JRE",
        "Setting up a Java development environment: JDK installation and your first project",
        "Your first Java program explained line by line: Hello World",
        "Java syntax basics: statements, blocks, and comments",
        "Variables and data types in Java: int, double, boolean, char, and more",
        "Type casting and type conversion in Java: implicit vs explicit",
    ]),
    ("Operators & Control Flow", [
        "Arithmetic and assignment operators in Java",
        "Relational and logical operators in Java",
        "The if-else statement in Java with practical examples",
        "The switch statement in Java, including switch expressions",
        "The for loop in Java: syntax and common patterns",
        "The while and do-while loops in Java",
        "Break, continue, and labeled loops in Java",
    ]),
    ("Arrays & Strings", [
        "Introduction to arrays in Java: declaration, initialization, and iteration",
        "Multidimensional arrays in Java",
        "Introduction to the String class in Java and string immutability",
        "Common String methods in Java: substring, split, replace, and more",
        "StringBuilder and StringBuffer in Java for efficient string building",
        "String formatting in Java with String.format() and text blocks",
    ]),
    ("Methods", [
        "Defining and calling methods in Java",
        "Method parameters and return types in Java",
        "Method overloading in Java",
        "Variable arguments (varargs) in Java",
        "Recursion in Java explained with simple examples",
    ]),
    ("OOP Fundamentals", [
        "Introduction to object-oriented programming concepts in Java",
        "Classes and objects in Java: the building blocks of OOP",
        "Constructors in Java: default, parameterized, and constructor overloading",
        "The this keyword in Java explained",
        "Instance members vs static members in Java",
        "Access modifiers in Java: public, private, protected, and default",
        "Encapsulation in Java: getters, setters, and data hiding",
        "Packages and imports in Java for organizing code",
    ]),
    ("Inheritance", [
        "Introduction to inheritance in Java: why and how classes extend each other",
        "The extends keyword and superclasses in Java",
        "Method overriding in Java",
        "The super keyword in Java",
        "Multilevel and hierarchical inheritance in Java",
        "The final keyword in Java: final variables, methods, and classes",
    ]),
    ("Polymorphism & Abstraction", [
        "Introduction to polymorphism in Java",
        "Compile-time vs runtime polymorphism in Java",
        "Abstract classes in Java",
        "Interfaces in Java: defining contracts for classes",
        "Default and static methods in Java interfaces",
        "Functional interfaces in Java explained",
    ]),
    ("Exception Handling", [
        "Introduction to exceptions in Java: what can go wrong and why it matters",
        "try-catch-finally blocks in Java",
        "Checked vs unchecked exceptions in Java",
        "Creating custom exceptions in Java",
        "The throw and throws keywords in Java",
        "Try-with-resources in Java for automatic resource management",
    ]),
    ("Collections Framework", [
        "Introduction to the Java Collections Framework",
        "The List interface and ArrayList in Java",
        "The LinkedList class in Java and when to use it",
        "The Set interface and HashSet in Java",
        "TreeSet and sorted collections in Java",
        "The Map interface and HashMap in Java",
        "TreeMap and LinkedHashMap in Java",
        "Iterating collections in Java: for-each, Iterator, and ListIterator",
        "Comparable and Comparator in Java for custom sorting",
        "The Queue and Deque interfaces in Java",
    ]),
    ("Generics", [
        "Introduction to generics in Java and why they matter",
        "Generic classes and generic methods in Java",
        "Bounded type parameters in Java generics",
        "Wildcards in Java generics: upper and lower bounds",
    ]),
    ("Java 8+ Features", [
        "Introduction to lambda expressions in Java",
        "Functional interfaces and lambdas working together in Java",
        "Introduction to the Stream API in Java",
        "Stream operations in Java: map, filter, and reduce",
        "Collectors and collecting stream results in Java",
        "The Optional class in Java for handling null safely",
        "Method references in Java",
        "The modern Date and Time API in Java (java.time)",
    ]),
    ("Multithreading & Concurrency", [
        "Introduction to multithreading in Java: why concurrency matters",
        "Creating threads in Java: extending Thread vs implementing Runnable",
        "The thread lifecycle and thread states in Java",
        "Synchronization in Java: avoiding race conditions",
        "The Executor framework in Java for managing thread pools",
        "Concurrent collections in Java: ConcurrentHashMap and friends",
        "The CompletableFuture class in Java for async programming",
        "Deadlocks in Java: what causes them and how to avoid them",
    ]),
    ("File I/O", [
        "Introduction to file handling in Java",
        "Reading files in Java with BufferedReader and Scanner",
        "Writing files in Java with BufferedWriter and FileWriter",
        "Java NIO: the Paths and Files classes",
        "Serialization in Java: saving objects to disk",
    ]),
    ("Memory Management", [
        "The Java memory model: stack vs heap explained",
        "Garbage collection in Java: how it works",
        "Understanding Java's JIT compiler",
        "Common memory leaks in Java and how to avoid them",
    ]),
    ("Design Patterns", [
        "Introduction to design patterns in Java and why they matter",
        "The Singleton design pattern in Java",
        "The Factory design pattern in Java",
        "The Builder design pattern in Java",
        "The Observer design pattern in Java",
        "The Strategy design pattern in Java",
        "The MVC design pattern in Java",
    ]),
    ("Database Connectivity (JDBC)", [
        "Introduction to JDBC in Java",
        "Connecting to a database with JDBC",
        "Executing queries with JDBC: Statement and PreparedStatement",
        "Connection pooling basics in Java",
    ]),
    ("Testing & Best Practices", [
        "Introduction to unit testing with JUnit in Java",
        "Writing your first JUnit test",
        "Mocking with Mockito in Java",
        "Java coding best practices and clean code principles",
        "Common Java interview questions and concepts recap",
    ]),
    ("Modern Java: Java 8, 17, and 21 Features", [
        "Java 8 overview: what changed and why it mattered",
        "Java 8 lambda expressions, deep dive",
        "Java 8 Stream API, deep dive",
        "Java 8 default and static interface methods",
        "Java 8 the Optional class, deep dive",
        "Java 8 the new Date and Time API, deep dive",
        "Java 9 through Java 16: key changes overview",
        "Java 17 overview: what's new in this LTS release",
        "Java 17 sealed classes explained",
        "Java 17 pattern matching for switch",
        "Java 17 records explained",
        "Java 21 overview: what's new in this LTS release",
        "Java 21 virtual threads explained",
        "Java 21 finalized pattern matching for switch and record patterns",
        "Choosing a Java version: LTS releases and migration tips",
    ]),
    ("Java Interview Questions & Answers", [
        "Interview question: what is the difference between == and equals() in Java? (with answer)",
        "Interview question: what is the difference between an abstract class and an interface in Java? (with answer)",
        "Interview question: explain the difference between HashMap and Hashtable in Java (with answer)",
        "Interview question: what is the difference between ArrayList and LinkedList in Java? (with answer)",
        "Interview question: explain method overloading vs method overriding in Java (with answer)",
        "Interview question: what is the difference between String, StringBuilder, and StringBuffer in Java? (with answer)",
        "Interview question: explain the Java memory model, stack vs heap (with answer)",
        "Interview question: what is the difference between checked and unchecked exceptions in Java? (with answer)",
        "Interview question: explain how HashMap works internally in Java (with answer)",
        "Interview question: what is the difference between final, finally, and finalize in Java? (with answer)",
        "Interview question: what is the difference between Comparable and Comparator in Java? (with answer)",
        "Interview question: explain the volatile and synchronized keywords in Java (with answer)",
        "Interview question: what is the difference between wait() and sleep() in Java? (with answer)",
        "Interview question: explain Java's garbage collection process (with answer)",
        "Interview question: what is the diamond problem and how does Java solve it? (with answer)",
        "Interview question: what is the difference between fail-fast and fail-safe iterators in Java? (with answer)",
        "Interview question: explain the Singleton pattern and thread safety in Java (with answer)",
        "Interview question: what is the difference between == and equals() for objects vs primitive types in Java? (with answer)",
        "Programming interview question: reverse a string in Java, multiple approaches explained with code",
        "Programming interview question: find duplicates in an array in Java, multiple approaches explained with code",
        "Programming interview question: check if a string is a palindrome in Java, explained with code",
        "Programming interview question: FizzBuzz and common coding-round variants in Java, explained with code",
        "Programming interview question: find the missing number in an array in Java, explained with code",
        "Programming interview question: reverse a linked list in Java, explained with code",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])  # keep slugs reasonably short
    return f"java-{seq:03d}-{base}"


def build_plan():
    plan = []
    seq = 1
    for module_name, topics in MODULES:
        for topic in topics:
            plan.append({
                "subject": "JAVA",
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
    for item in plan[:5]:
        print(item)
