# 온디바이스 언어 모델은 MVP에 넣지 않고 향후 지원으로 둔다

MVP의 모든 판단은 Jev로 통일하고, APK에는 언어 모델을 넣지 않는다. 검토한 후보는 FunctionGemma 270M(한국어 3/20), 송곳 Songgot-L/M/X, LFM2.5-350M, HyperCLOVAX-SEED 0.5B다. 한국어 정확도가 확인된 작은 모델이 없었고, 송곳은 llama.cpp를 새로 들여와야 하며, Pleos 가이드의 앱 RAM 400MB 기준을 넘길 위험이 있었다. 기획서의 확대 계획에는 "온디바이스 한국어 음성 명령 모델(송곳 등)로 네트워크 없이도 음성 명령을 처리"를 넣는다. 후보와 수치는 `docs/research/idea-comparison.md`에 있다.
