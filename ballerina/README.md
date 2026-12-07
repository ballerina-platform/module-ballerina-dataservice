## Overview

A data service exposes the tables of a database as a REST (HTTP) or GraphQL CRUD API, with no hand-written service code. `bal persist` generates it from a persist model, and the `ballerina/dataservice` package supports the generated services.

The package holds the `@dataservice:Expose` annotation, which selects the entities a data service exposes and the actions each allows, and the protocol-neutral runtime that generated services call.

### Key Features

- `@dataservice:Expose` selects the entities a data service exposes, the actions each allows and their scopes
- `@dataservice:ReadOnly`, `@dataservice:Immutable` and `@dataservice:Internal` control what the service does with a field
- A compiler plugin checks the annotations while the model is edited and when `bal persist` generates
- A protocol-neutral runtime for filters, sorting, paging, `fields`, relation reads, value conversions and the error body

### When to use

Use a data service when the API is the tables as they are: create, read, update and delete, with filters, sorting, paging, relations and auth scopes. For custom business logic, a response shaped differently from the tables, or an operation that spans entities, write an `http` or `graphql` service that calls the generated persist client instead, as `ballerinax/persist.sql` shows. A service of the same protocol in the same package can attach to the generated `dataserviceListener` under another base path, so both are served on one port.

## Quick start

For an existing database, `bal persist pull` creates the model from its tables and enables the data service, and `bal build` generates the persist client and the data service into `generated/`:

```bash
bal persist pull --datastore mysql --host localhost --port 3306 --user root --database db --dataservice http
bal build
```

`--datastore` takes `mysql`, `mssql` or `postgresql`. For the other options of the command, see the `bal persist` tool, [`ballerina/tool.persist`](https://central.ballerina.io/ballerina/tool.persist/latest).

For a new model:

1. Add the persist entry with a data service to the package:

    ```bash
    bal persist add --datastore h2 --dataservice http
    ```

2. Annotate each entity to expose in `persist/model.bal`. A bare annotation allows every action:

    ```ballerina
    import ballerina/dataservice;
    import ballerina/persist as _;

    @dataservice:Expose
    type Employee record {|
        readonly int id;
        string name;
    |};

    @dataservice:Expose {operations: [dataservice:READ]}
    type Department record {|
        readonly int id;
        string name;
    |};
    ```

3. Build the package. The persist client and the data service are generated into `generated/`:

    ```bash
    bal build
    ```

For the details, see the [specification](https://github.com/ballerina-platform/module-ballerina-dataservice/blob/main/docs/spec/spec.md).
