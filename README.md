# SWRLAPI integration tests

Public API integration tests for rules, SQWRL queries, OWL reasoning, datatype
semantics, conversions, rendering and ontology changes. The `protege-6` branch
tests the **2.1.5-SNAPSHOT / OWLAPI 5.5.1** sibling sources.

## Run the suite

Use JDK 17 and Maven 3.9, with the sibling repositories on `protege-6`. From their
workspace root:

```sh
mvn -B -f swrlapi-project/pom.xml -Pcore,nullness,static-analysis clean verify
```

The reactor supplies current library/engine artifacts. `verify` runs and checks
Failsafe integration tests; `test` alone does not. The core suite requires no
Protégé installation, live services or credentials. Reports are in
`target/failsafe-reports` and logs in `target/logs` in this repository.

A focused datatype/reasoner run uses the same source reactor:

```sh
mvn -B -f swrlapi-project/pom.xml -Pcore \
  -Dtest=LiteralValuesTest,DatatypeRuleTest,DatatypeMembershipTest,OperandTraversalTest,OWL2RLRuleTest \
  -Dsurefire.failIfNoSpecifiedTests=false \
  -Dit.test=DatatypeConformanceIT,OWL2RLRemainingRulesIT,DroolsOWLReasonerIT verify
```

Confirm that the selected classes ran and inspect failures, errors and skips.
The Surefire option permits producer modules without matching unit classes;
it does not waive the selected integration tests. A focused run supplements the full gate.
Plugin packaging and actual Protégé GUI checks have separate runbook commands.

[Build guide](https://github.com/protegeproject/swrlapi-project/blob/protege-6/README.md) · [Runbook](https://github.com/protegeproject/swrlapi-project/blob/protege-6/ops/runbook.md) · [Roadmap](https://github.com/protegeproject/swrlapi-project/blob/protege-6/ops/roadmap.md)

## License

[BSD 2-Clause](license.txt), copyright Stanford University.
