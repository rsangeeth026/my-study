# My Study - Multilingual AI Study Assistant (Android)

> Status: in active development.

An Android app for school and college students. The student picks a subject, asks a question in their own language, and gets an exam-focused answer in one consistent format.

## Features

- Subject picker: Tamil, English, Maths, Science, Social, Physics, Chemistry, Biology, Computer
- Fixed answer format: short answer, main answer with highlighted exam keywords, text diagram, exam tips (likely 2, 5 and 10 mark questions), memory trick
- Consensus answers: each question goes to 3 AI experts in parallel (Kotlin coroutines). A final step keeps the points most experts agree on and adds a confidence line
- Multilingual UI and answers: Tamil, Tanglish, English, Hindi, Telugu

## Tech stack

Kotlin, Jetpack Compose, Material 3, Kotlin Coroutines, Firebase AI Logic (Gemini), Android Studio

## Run it locally

1. Clone the repo and open it in Android Studio
2. Create a Firebase project, add an Android app with package name `com.example.nyfirstapp`
3. Download `google-services.json` and put it in `app/` (not committed to this repo)
4. In the Firebase console, enable AI Logic with the Gemini Developer API
5. Run on an emulator or device (minSdk 26)

## Roadmap

- Remember the selected language between sessions
- Real diagrams as images
- More languages (Malayalam, Kannada)
- Play Integrity App Check before any public release

## Author

R Sangeeth - B.E. Computer Science and Engineering (2027), Mahendra Institute of Technology
rsangeeth026@gmail.com | [LinkedIn](https://linkedin.com/in/sangeeth-r-243541406)
