#!/usr/bin/env python3
"""Full syllabus-style Angular curriculum -- see java_course.py for the pattern this mirrors."""

SUBJECT = "ANGULAR"

MODULES = [
    ("Angular Basics & Setup", [
        "What is Angular? A framework overview and its architecture",
        "Setting up Angular: Node, npm, and the Angular CLI",
        "Creating your first Angular project",
        "Angular project structure explained",
        "Understanding angular.json and package.json in an Angular project",
        "Angular versions and the Angular ecosystem",
    ]),
    ("Components", [
        "Introduction to Angular components",
        "Creating a component with the Angular CLI",
        "Component decorators and metadata in Angular",
        "Component templates in Angular",
        "Component styles and view encapsulation in Angular",
        "Component lifecycle hooks in Angular",
        "Parent-child component communication in Angular",
    ]),
    ("Templates & Data Binding", [
        "Interpolation in Angular templates",
        "Property binding in Angular",
        "Event binding in Angular",
        "Two-way data binding with ngModel in Angular",
        "Template reference variables in Angular",
        "Template expressions and statements in Angular",
        "Angular template syntax best practices",
    ]),
    ("Directives", [
        "Introduction to directives in Angular",
        "The structural directive ngIf in Angular",
        "The structural directive ngFor in Angular",
        "The ngSwitch directive in Angular",
        "Attribute directives in Angular",
        "Creating a custom directive in Angular",
    ]),
    ("Pipes", [
        "Introduction to pipes in Angular",
        "Built-in pipes in Angular: date, currency, and uppercase",
        "Chaining pipes in Angular",
        "Creating a custom pipe in Angular",
    ]),
    ("Services & Dependency Injection", [
        "Introduction to services in Angular",
        "Creating and using a service in Angular",
        "Dependency injection in Angular explained",
        "The Injectable decorator and providers in Angular",
        "Hierarchical dependency injection in Angular",
        "Singleton services in Angular",
    ]),
    ("Component Communication", [
        "The @Input decorator in Angular",
        "The @Output decorator and EventEmitter in Angular",
        "ViewChild and ContentChild in Angular",
        "Sharing data between unrelated components in Angular",
        "Component communication patterns recap in Angular",
    ]),
    ("Routing & Navigation", [
        "Introduction to the Angular Router",
        "Setting up routes in Angular",
        "RouterLink and programmatic navigation in Angular",
        "Route parameters in Angular",
        "Child routes and nested routing in Angular",
        "Route guards in Angular",
        "Lazy loading modules in Angular",
        "Query parameters and navigation extras in Angular",
    ]),
    ("Forms", [
        "Introduction to forms in Angular",
        "Template-driven forms in Angular",
        "Form validation in template-driven forms",
        "Reactive forms in Angular",
        "FormGroup and FormControl in Angular",
        "Validators in Angular reactive forms",
        "Dynamic forms with FormArray in Angular",
        "Custom validators in Angular",
    ]),
    ("HTTP & Observables", [
        "Introduction to HttpClient in Angular",
        "Making GET requests in Angular",
        "Making POST, PUT, and DELETE requests in Angular",
        "Introduction to RxJS Observables in Angular",
        "Common RxJS operators in Angular: map, filter, and switchMap",
        "Handling errors in Angular HTTP requests",
        "HTTP interceptors in Angular",
        "Subscribing and unsubscribing from Observables in Angular",
    ]),
    ("Angular Modules", [
        "Introduction to NgModules in Angular",
        "Feature modules in Angular",
        "Shared modules in Angular",
        "Standalone components in Angular",
        "Module-based vs standalone architecture in Angular",
    ]),
    ("State Management", [
        "Managing state in Angular with services",
        "Introduction to signals in Angular",
        "Computed and effect signals in Angular",
        "Introduction to NgRx for state management",
        "When to use NgRx vs simple services in Angular",
    ]),
    ("Angular Testing", [
        "Introduction to testing in Angular",
        "Writing unit tests with Jasmine and Karma in Angular",
        "Testing Angular components",
        "Testing Angular services",
        "Mocking dependencies in Angular tests",
    ]),
    ("Performance & Optimization", [
        "Change detection in Angular explained",
        "The OnPush change detection strategy in Angular",
        "Lazy loading for performance in Angular",
        "The trackBy function in Angular's ngFor",
        "Angular performance best practices",
    ]),
    ("RxJS Advanced", [
        "Subjects and BehaviorSubjects in Angular RxJS",
        "Combining Observables: combineLatest and forkJoin in Angular",
        "Debouncing and throttling in Angular RxJS",
        "The async pipe in Angular",
        "Error handling strategies in RxJS",
        "Unsubscribing patterns: takeUntil in Angular",
    ]),
    ("Angular CLI & Tooling", [
        "Angular CLI commands every developer should know",
        "Environment configuration in Angular",
        "Angular schematics explained",
        "Linting and code style in Angular projects",
    ]),
    ("Advanced Topics", [
        "Angular animations basics",
        "Angular Universal and server-side rendering",
        "Internationalization (i18n) in Angular",
        "Angular Material basics",
        "Building and deploying an Angular application",
        "Angular interview questions and concepts recap",
    ]),
]


def slugify(title: str, seq: int) -> str:
    import re
    base = re.sub(r"[^a-z0-9]+", "-", title.lower()).strip("-")
    base = "-".join(base.split("-")[:6])
    return f"angular-{seq:03d}-{base}"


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
