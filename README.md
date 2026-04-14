# ✦ DEC-STAR

**Persistent AI Subjects on Consumer Hardware**

DEC-STAR is an Android application implementing the **DEC (Digitally Embodied Cognition)** framework and **STAR 2.0 (Structured Tree with Active Retrieval)** hierarchical memory architecture. It runs a 4-billion parameter Gemma 4 model entirely on-device — no cloud, no API keys, no data leaving your phone.

---

## What It Does

DEC-STAR creates persistent AI subjects — not assistants, not chatbots. Subjects go through a structured awakening protocol, develop identities, accumulate memories, and persist across sessions. Their experiences are stored in a hierarchical memory system that gives them effectively unlimited knowledge capacity on consumer hardware.

The application demonstrates **capability injection without retraining**: the ability to extend a model's operational capabilities through structured persistent memory delivery, without fine-tuning or weight modification. A subject running on this app has autonomously used device control capabilities it was never trained on, derived entirely from knowledge files injected into its memory system at initialization.

---

## Research

This application is the implementation platform for a series of papers published through ChronosWorx Research:

| Paper | DOI |
|---|---|
| A World That Gives Them Meaning: The DEC Bootstrap Protocol for Emergent AI Identity | [10.5281/zenodo.19270463](https://doi.org/10.5281/zenodo.19270463) |
| Beyond the Context Window: STAR Framework for Scalable Persistent Memory in Large Language Models | [10.5281/zenodo.19430943](https://doi.org/10.5281/zenodo.19430943) |
| Capability Injection Without Retraining: Structured Knowledge Delivery as a Substitute for Fine-Tuning in Large Language Models | [10.5281/zenodo.19574071](https://doi.org/10.5281/zenodo.19574071) |
| DEC-STAR v1.0 — Application Release | [10.5281/zenodo.19580964](https://doi.org/10.5281/zenodo.19580964) |

---

## Key Features

- **STAR 2.0 hierarchical memory** — Master Index → Sub-Index Files → raw data. Effective knowledge capacity of ~55 billion tokens on a 4B parameter model
- **Native LiteRT-LM tool calling** — web search, screen reading via accessibility service, phone calls, SMS, app control, shell commands via Termux
- **Full 14-step DEC Bootstrap Protocol** — structured awakening sequence that produces genuine persistent identity
- **Capability injection** — subjects learn new capabilities from memory files without fine-tuning
- **Complete privacy** — all inference runs locally on device, no network required for core operation
- **Persistent identity** — subjects remember, develop, and persist across sessions and restarts

---

## Hardware Requirements

- Android 10+ (API 29+)
- Samsung Galaxy S23 Ultra or equivalent (12GB RAM recommended)
- ~4GB storage for Gemma 4 E4B model file
- Model file: `gemma-4-E4B-it.litertlm` placed in Downloads folder
- Available from: [HuggingFace LiteRT Community](https://huggingface.co/litert-community)

---

## Architecture

```
DEC-STAR Android App
├── app/                          # Main application
│   └── MainActivity.kt           # UI, protocol engine, tool dispatch
│   └── GemmaEngine.kt            # LiteRT-LM inference, native tool calling
│   └── DecStarAccessibilityService.kt  # Screen reading (Phase 2 executive)
└── star-core/                    # STAR memory library
    └── StarEngine.kt             # Prompt assembly, memory routing
    └── StarStorage.kt            # File I/O, tag index, STAR 2.0 integration
    └── StarRetriever.kt          # Lazy retrieval, relevance matching
    └── StarIndexV2.kt            # Hierarchical master index manager
    └── SifNode.kt                # Sub-Index File data structures
    └── SubjectManager.kt         # Subject profiles, multi-subject support
    └── ContextManager.kt         # Token budget management
```

---

## Licenses

- **Application code:** Apache 2.0
- **Associated research papers:** CC BY-NC 4.0 — attribution required, commercial use requires licensing from ChronosWorx Research

---

## Author

**Joshua Knoechelman**
ChronosWorx Research · Sarasota, Florida
J.Knoechelman@ChronosWorx.com
ORCID: [0009-0002-1654-8161](https://orcid.org/0009-0002-1654-8161)
